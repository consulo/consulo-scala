package org.jetbrains.plugins.scala
package codeInsight
package intention
package controlFlow

import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.Language
import consulo.language.editor.intention.ElementIntentionTool
import consulo.language.editor.intention.IntentionContext
import consulo.language.editor.intention.IntentionExample
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.localize.LocalizeValue
import consulo.annotation.component.ExtensionImpl

import consulo.application.CommonBundle
import consulo.language.editor.intention.preview.IntentionPreviewUtils
import consulo.undoRedo.CommandProcessor
import consulo.codeEditor.{Editor, EditorPopupHelper}
import consulo.ui.ex.popup.JBPopupFactory
import consulo.language.ast.IElementType
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiDocumentManager, PsiElement}
import org.jetbrains.annotations.Nls
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes
import org.jetbrains.plugins.scala.lang.psi.api.ScalaFile
import org.jetbrains.plugins.scala.lang.psi.api.base.patterns.ScCaseClause
import org.jetbrains.plugins.scala.lang.psi.api.expr._
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory._
import org.jetbrains.plugins.scala.lang.resolve.processor.CompletionProcessor
import org.jetbrains.plugins.scala.lang.resolve.{ScalaResolveResult, ScalaResolveState, StdKinds}
import org.jetbrains.plugins.scala.project.ProjectContext

@ExtensionImpl
final class ReplaceDoWhileWithWhileIntention extends ElementIntentionTool {
  import ReplaceDoWhileWithWhileIntention._

  override def getId: String = "scala.ReplaceDoWhileWithWhileIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupControlFlow())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.replaceDoWhileWithWhileDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.replaceDoWhileWithWhileBefore(), ScalaIntentionLocalize.replaceDoWhileWithWhileAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.replace.do.while.with.while"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) getName else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean = {
    val result =
      for {
        doStmt <- Option(PsiTreeUtil.getParentOfType(element, classOf[ScDo], false))
        condition <- doStmt.condition
        body <- doStmt.body
      } yield {
        val offset = editor.getCaretModel.getOffset
        //offset is on the word "do" or "while"
        (offset >= doStmt.getTextRange.getStartOffset && offset < body.getTextRange.getStartOffset) ||
          (offset > body.getTextRange.getEndOffset && offset < condition.getTextRange.getStartOffset)
      }

    result.contains(true)
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    implicit val ctx: ProjectContext = project
    //check for name conflicts
    val hasNameConflict =
      for {
        doStmt <- Option(PsiTreeUtil.getParentOfType(element, classOf[ScDo]))
        body <- doStmt.body
        doStmtParent <- doStmt.parent
      } yield {
        declaredNames(body).intersect(declaredNames(doStmtParent)).nonEmpty
      }

    if (hasNameConflict.contains(true)) {
      showNotification(ScalaCodeInsightBundle.message("this.action.will.cause.name.conflict"))
      return
    }

    doReplacement()

    def showNotification(@Nls text: String): Unit = {
      if (IntentionPreviewUtils.isPreviewElement(element)) doReplacement()
      else {
        val popupFactory = JBPopupFactory.getInstance
        val popup = popupFactory.createConfirmation(text, CommonBundle.getContinueButtonText, CommonBundle.getCancelButtonText, () => {
          //to make action Undoable
          CommandProcessor.getInstance().executeCommand(project, () => doReplacement(), null, null)
        }, 0)
        EditorPopupHelper.getInstance.showPopupInBestPositionFor(editor, popup)
      }
    }

    def doReplacement(): Unit = {
      for {
        doStmt <- Option(PsiTreeUtil.getParentOfType(element, classOf[ScDo]))
        condition <- doStmt.condition
        body <- doStmt.body
        doStmtParent <- doStmt.parent
      } {
        val bodyText = body.getText

        val newWhileStmt = createExpressionFromText(s"while (${condition.getText}) $bodyText", element)
        val newBody = createExpressionFromText(bodyText, element)

        val parentBlockHasBraces: Boolean = doStmt.getParent.children.map(_.getNode.getElementType).contains(ScalaTokenTypes.tLBRACE)

        val parentBlockNeedBraces: Boolean = doStmtParent match {
          case _: ScalaFile => false
          case block: ScBlock => block.getParent match {
            case _: ScCaseClause => false
            case _ => true
          }
          case _ => true
        }

        IntentionPreviewUtils.write { () =>
          val newDoStmt =
            if (!parentBlockHasBraces && parentBlockNeedBraces) {
              val doStmtInBraces =
                doStmt.replaceExpression(createBlockFromExpr(doStmt, element), removeParenthesis = true)
              PsiTreeUtil.findChildOfType(doStmtInBraces, classOf[ScDo], true)
            } else doStmt
          val newExpression: ScExpression = newDoStmt.replaceExpression(newWhileStmt, removeParenthesis = true)
          val parent = newExpression.getParent

          val bodyElements = newBody match {
            case _: ScBlock => newBody.children
            case _: ScExpression => Iterator(newBody)
          }

          for (elem <- bodyElements) {
            val elementType: IElementType = elem.getNode.getElementType
            if (elementType != ScalaTokenTypes.tLBRACE && elementType != ScalaTokenTypes.tRBRACE)
              parent.addBefore(elem, newExpression)
          }
          parent.addBefore(createNewLine(), newExpression)

          PsiDocumentManager.getInstance(project).commitDocument(editor.getDocument)
        }
      }
    }
  }
}

object ReplaceDoWhileWithWhileIntention {
  private def declaredNames(element: PsiElement): Set[String] = {
    val firstChild: PsiElement = element.getFirstChild
    val processor = new CompletionProcessor(StdKinds.refExprLastRef, firstChild, withImplicitConversions = true)
    element.processDeclarations(processor, ScalaResolveState.empty, firstChild, firstChild)
    val candidates: Set[ScalaResolveResult] = processor.candidatesS

    candidates.map(_.name)
  }
}
