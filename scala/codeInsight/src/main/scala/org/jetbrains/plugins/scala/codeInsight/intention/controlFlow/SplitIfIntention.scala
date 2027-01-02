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

import consulo.language.editor.intention.preview.IntentionPreviewUtils
import consulo.codeEditor.Editor
import consulo.application.dumb.DumbAware
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiDocumentManager, PsiElement}
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.ScalaPsiUtil
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScExpression, ScIf, ScInfixExpr, ScParenthesisedExpr}
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createElementFromText
import org.jetbrains.plugins.scala.project.ScalaFeatures

@ExtensionImpl
final class SplitIfIntention extends ElementIntentionTool with DumbAware {
  override def getId: String = "scala.SplitIfIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupControlFlow())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.splitIfDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.splitIfBefore(), ScalaIntentionLocalize.splitIfAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.split.if"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) LocalizeValue.of(ScalaCodeInsightBundle.message("split.into.2.if.s")) else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean =
    element.parentOfType(classOf[ScIf], strict = false).exists {
      case ScIf(Some(ScInfixExpr(_, operation, _)), _, _) if caretIsInRange(operation)(using editor) =>
        operation.refName == "&&"
      case _ => false
    }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    val ifStmt = PsiTreeUtil.getParentOfType(element, classOf[ScIf], false)
    if (ifStmt == null || !ifStmt.isValid) return

    val ScIf(Some(infix: ScInfixExpr), Some(ElementText(thenBranchText)), maybeElseBranch) = ifStmt: @unchecked
    val ScInfixExpr.withAssoc(base, _, argument) = infix

    def conditionText(e: ScExpression): String = (e match {
      case ScParenthesisedExpr(expression) => expression
      case expression => expression
    }).getText.trim

    val prefix =
      s"""if (${conditionText(base)})
         |if (${conditionText(argument)}) $thenBranchText""".stripMargin

    val suffix = maybeElseBranch match {
      case Some(ElementText(text)) =>
        val separator = if (prefix.trim.endsWith("}")) ' ' else '\n'
        s"""${separator}else $text
           |else $text""".stripMargin
      case _ => ""
    }

    import ifStmt.projectContext
    implicit val features: ScalaFeatures = element
    val start = ifStmt.getTextRange.getStartOffset
    val newIfStmt = ScalaPsiUtil.convertIfToBracelessIfNeeded(createElementFromText[ScIf](prefix + suffix, element), recursive = true)
    val diff = newIfStmt.condition.get.getTextRange.getStartOffset - newIfStmt.getTextRange.getStartOffset

    IntentionPreviewUtils.write { () =>
      ifStmt.replaceExpression(newIfStmt, removeParenthesis = true)
      editor.getCaretModel.moveToOffset(start + diff)
      PsiDocumentManager.getInstance(project).commitDocument(editor.getDocument)
    }
  }
}
