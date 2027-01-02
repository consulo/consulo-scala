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

import consulo.application.dumb.DumbAware
import consulo.language.psi.PsiElement
import consulo.language.psi.util.PsiTreeUtil
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.expr.ScInfixExpr

@ExtensionImpl
final class NegateComparisonIntention extends ElementIntentionTool with DumbAware {
  import NegateComparisonIntention._

  override def getId: String = "scala.NegateComparisonIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupBoolean())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.negateComparisonDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.negateComparisonBefore(), ScalaIntentionLocalize.negateComparisonAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.negate.comparison"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue = {
    val editor = context.editor
    val infixExpr: ScInfixExpr = PsiTreeUtil.getParentOfType(element, classOf[ScInfixExpr], false)
    if (infixExpr == null) return null

    val operation = infixExpr.operation
    val refName = operation.refName
    Replacement.get(refName) match {
      case Some(replacement) if caretIsInRange(operation)(using editor) =>
        LocalizeValue.of(ScalaCodeInsightBundle.message("negate.operation.to.inverse", refName, replacement))
      case _ => null
    }
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    val infixExpr: ScInfixExpr = PsiTreeUtil.getParentOfType(element, classOf[ScInfixExpr], false)
    if (infixExpr == null || !infixExpr.isValid) return

    val ScInfixExpr(ElementText(baseText), operation, ElementText(argumentText)) = infixExpr: @unchecked
    val text = s"$baseText ${Replacement(operation.refName)} $argumentText"
    negateAndValidateExpression(infixExpr, text)(using project, editor)
  }
}

object NegateComparisonIntention {
  private val Replacement = Map(
    "==" -> "!=",
    "!=" -> "==",
    ">" -> "<=",
    "<" -> ">=",
    ">=" -> "<",
    "<=" -> ">"
  )
}
