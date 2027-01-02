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
import org.jetbrains.plugins.scala.extensions.ParenthesizedElement.Ops
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.expr._
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createExpressionFromText
import org.jetbrains.plugins.scala.project.{ProjectContext, ScalaFeatures}

import scala.util.chaining.scalaUtilChainingOps

@ExtensionImpl
final class FlipComparisonInInfixExprIntention extends ElementIntentionTool with DumbAware {
  import FlipComparisonInInfixExprIntention._

  override def getId: String = "scala.FlipComparisonInInfixExprIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupBoolean())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.flipComparisonInInfixExprDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.flipComparisonInInfixExprBefore(), ScalaIntentionLocalize.flipComparisonInInfixExprAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.flip.comparison.in.infix.expression"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue = {
    val editor = context.editor
    val infixExpr = PsiTreeUtil.getParentOfType(element, classOf[ScInfixExpr], false)
    if (infixExpr == null) return null

    val operation = infixExpr.operation
    val refName = operation.refName

    Replacement.get(refName) match {
      case Some(replacement) if caretIsInRange(operation)(using editor) =>
        val text =
          if (replacement == refName) ScalaCodeInsightBundle.message("flip.operation", refName)
          else ScalaCodeInsightBundle.message("flip.operation.to.inverse", refName, replacement)
        LocalizeValue.of(text)
      case _ => null
    }
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    val infixExpr = PsiTreeUtil.getParentOfType(element, classOf[ScInfixExpr], false)
    if (infixExpr == null || !infixExpr.isValid) return

    val ScInfixExpr.withAssoc(ElementText(baseText), operation, ElementText(argumentText)) = infixExpr

    val start = infixExpr.getTextRange.getStartOffset
    val diff = editor.getCaretModel.getOffset - operation.nameId.getTextRange.getStartOffset

    import infixExpr.projectContext
    val newInfixExpr = createFlippedInfixExpr(baseText, operation, argumentText)(element)

    val size = newInfixExpr.operation.nameId.getTextRange.getStartOffset -
      newInfixExpr.getTextRange.getStartOffset

    IntentionPreviewUtils.write { () =>
      infixExpr.replace(newInfixExpr)
      editor.getCaretModel.moveToOffset(start + diff + size)
      PsiDocumentManager.getInstance(project).commitDocument(editor.getDocument)
    }
  }
}

object FlipComparisonInInfixExprIntention {
  private val Replacement = Map(
    "equals" -> "equals",
    "==" -> "==",
    "!=" -> "!=",
    "eq" -> "eq",
    "ne" -> "ne",
    ">" -> "<",
    "<" -> ">",
    ">=" -> "<=",
    "<=" -> ">=",
    "&&" -> "&&",
    "||" -> "||"
  )

  private def createFlippedInfixExpr(baseText: String, operation: ScReferenceExpression, argumentText: String)
                                    (features: ScalaFeatures)
                                    (implicit ctx: ProjectContext): ScInfixExpr =
    createExpressionFromText(s"($argumentText) ${Replacement(operation.refName)} ($baseText)", features)
      .asInstanceOf[ScInfixExpr]
      .tap { infix =>
        stripUnnecessaryParentheses(infix.left)
        stripUnnecessaryParentheses(infix.right)
      }

  private def stripUnnecessaryParentheses(expr: ScExpression): Unit = expr match {
    case e: ScParenthesisedExpr if e.isParenthesisRedundant =>
      // if there already were parentheses in the expression before refactoring,
      // then keep one pair when stripping unnecessary parentheses
      e.doStripParentheses(keepOnePair = e.isNestingParenthesis)
    case _ =>
  }
}
