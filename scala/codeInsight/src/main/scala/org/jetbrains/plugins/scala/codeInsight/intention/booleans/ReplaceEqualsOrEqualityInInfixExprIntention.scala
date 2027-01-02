package org.jetbrains.plugins.scala
package codeInsight
package intention
package booleans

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
import consulo.application.dumb.DumbAware
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiDocumentManager, PsiElement}
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.expr.ScInfixExpr
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createExpressionFromText

@ExtensionImpl
final class ReplaceEqualsOrEqualityInInfixExprIntention extends ElementIntentionTool with DumbAware {
  import ReplaceEqualsOrEqualityInInfixExprIntention._

  override def getId: String = "scala.ReplaceEqualsOrEqualityInInfixExprIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupBoolean())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.replaceEqualsOrEqualityInInfixExprDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.replaceEqualsOrEqualityInInfixExprBefore(), ScalaIntentionLocalize.replaceEqualsOrEqualityInInfixExprAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.replace.equals.or.equality.in.infix.expression"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue = {
    val editor = context.editor
    val infixExpr: ScInfixExpr = PsiTreeUtil.getParentOfType(element, classOf[ScInfixExpr], false)
    if (infixExpr == null) return null

    val operation = infixExpr.operation
    val refName = operation.refName

    Replacement.get(refName) match {
      case Some(replacement) if caretIsInRange(operation)(using editor) =>
        LocalizeValue.of(ScalaCodeInsightBundle.message("replace.refname.with.replacement", refName, replacement))
      case _ => null
    }
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    val infixExpr: ScInfixExpr = PsiTreeUtil.getParentOfType(element, classOf[ScInfixExpr], false)
    if (infixExpr == null || !infixExpr.isValid) return

    val ScInfixExpr.withAssoc(ElementText(baseText), operation, ElementText(argumentText)) = infixExpr

    import infixExpr.projectContext
    val start = infixExpr.getTextRange.getStartOffset

    val newInfixExpr =
      createExpressionFromText(s"$baseText ${Replacement(operation.refName)} $argumentText", element)
        .asInstanceOf[ScInfixExpr]

    val size = newInfixExpr.operation.nameId.getTextRange.getStartOffset -
      newInfixExpr.getTextRange.getStartOffset

    IntentionPreviewUtils.write { () =>
      infixExpr.replace(newInfixExpr)
      editor.getCaretModel.moveToOffset(start + size)
      PsiDocumentManager.getInstance(project).commitDocument(editor.getDocument)
    }
  }
}

object ReplaceEqualsOrEqualityInInfixExprIntention {
  private val Replacement = Map(
    "equals" -> "==",
    "==" -> "equals"
  )
}
