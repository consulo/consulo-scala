package org.jetbrains.plugins.scala.codeInsight.intention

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

import consulo.language.editor.intention.preview.IntentionPreviewUtils
import consulo.codeEditor.Editor
import consulo.application.dumb.DumbAware
import consulo.project.Project
import consulo.language.psi.PsiElement
import consulo.language.impl.psi.CodeEditUtil
import consulo.language.psi.util.PsiTreeUtil
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.editor.AutoBraceAdvertiser
import org.jetbrains.plugins.scala.extensions.PsiElementExt
import org.jetbrains.plugins.scala.lang.psi.api.expr._
import org.jetbrains.plugins.scala.lang.psi.api.statements.{ScFunctionDefinition, ScPatternDefinition}
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createExpressionFromText
import org.jetbrains.plugins.scala.util.IntentionAvailabilityChecker

/**
 * Jason Zaugg
 */
@ExtensionImpl
class AddBracesIntention extends ElementIntentionTool with DumbAware {
  override def getId: String = "scala.AddBracesIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupExpressions())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.addBracesDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.addBracesBefore(), ScalaIntentionLocalize.addBracesAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.add.braces"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.project, context.editor, element)) LocalizeValue.of(ScalaBundle.message("add.braces.around.single.line.expression")) else null

  private def isAvailable(project: Project, editor: Editor, element: PsiElement): Boolean =
    check(project, editor, element).isDefined && IntentionAvailabilityChecker.checkIntention(this, element)

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    if (element == null || !element.isValid) return
    check(project, editor, element) match {
      case Some(x) => x()
      case None =>
    }
  }

  private def check(project: Project, editor: Editor, element: PsiElement): Option[() => Unit] = {
    val classes = Seq(classOf[ScPatternDefinition], classOf[ScIf], classOf[ScFunctionDefinition], classOf[ScTry],
      classOf[ScFinallyBlock], classOf[ScWhile], classOf[ScDo])

    def isAncestorOfElement(ancestor: PsiElement) = PsiTreeUtil.isContextAncestor(ancestor, element, false)

    val expr: Option[ScExpression] = element.parentOfType(classes).flatMap {
      case ScPatternDefinition.expr(e) if isAncestorOfElement(e) => Some(e)
      case ifStmt: ScIf =>
        ifStmt.thenExpression.filter(isAncestorOfElement).orElse(ifStmt.elseExpression.filter(isAncestorOfElement))
      case funDef: ScFunctionDefinition =>
        funDef.body.filter(isAncestorOfElement)
      case tryExpr: ScTry =>
        tryExpr.expression.filter(isAncestorOfElement)
      case finallyBlock: ScFinallyBlock =>
        finallyBlock.expression.filter(isAncestorOfElement)
      case whileStmt: ScWhile =>
        whileStmt.expression.filter(isAncestorOfElement)
      case doStmt: ScDo =>
        doStmt.body.filter(isAncestorOfElement)
      case _ => None
    }
    val oneLinerExpr: Option[ScExpression] = expr.filter {
      x =>
        val startLine = editor.getDocument.getLineNumber(x.getTextRange.getStartOffset)
        val endLine = editor.getDocument.getLineNumber(x.getTextRange.getEndOffset)
        val isBlock = x match {
          case _: ScBlockExpr => true
          case _ => false

        }
        startLine == endLine && !isBlock
    }
    oneLinerExpr.map { expr =>
      () => {
        CodeEditUtil.replaceChild(
          expr.getParent.getNode,
          expr.getNode,
          createExpressionFromText("{\n%s}".format(expr.getText), expr)(using expr.getManager).getNode
        )

        if (!IntentionPreviewUtils.isIntentionPreviewActive)
          AutoBraceAdvertiser.advertiseAutoBraces(project)
      }
    }
  }
}
