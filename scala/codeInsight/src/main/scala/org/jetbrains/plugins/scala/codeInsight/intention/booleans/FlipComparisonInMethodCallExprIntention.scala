package org.jetbrains.plugins.scala.codeInsight.intention.booleans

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
import org.jetbrains.plugins.scala.codeInsight.intention.booleans.FlipComparisonInMethodCallExprIntention.{Replacement, createFlippedCall}
import org.jetbrains.plugins.scala.codeInsight.intention.caretIsInRange
import org.jetbrains.plugins.scala.extensions.ParenthesizedElement.Ops
import org.jetbrains.plugins.scala.lang.psi.ScalaPsiUtil
import org.jetbrains.plugins.scala.lang.psi.api.expr._
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createExpressionFromText
import org.jetbrains.plugins.scala.project.{ProjectContext, ScalaFeatures}

import scala.util.chaining.scalaUtilChainingOps

@ExtensionImpl
final class FlipComparisonInMethodCallExprIntention extends ElementIntentionTool with DumbAware {
  override def getId: String = "scala.FlipComparisonInMethodCallExprIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupBoolean())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.flipComparisonInMethodCallExprDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.flipComparisonInMethodCallExprBefore(), ScalaIntentionLocalize.flipComparisonInMethodCallExprAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.flip.comparison.in.method.call.expression"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) getName else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean = {
    val methodCallExpr: ScMethodCall = PsiTreeUtil.getParentOfType(element, classOf[ScMethodCall], false)
    if (methodCallExpr == null || methodCallExpr.args.exprs.sizeIs != 1) return false

    val operation = methodCallExpr.getInvokedExpr match {
      case ref: ScReferenceExpression => ref
      case _ => return false
    }
    val refName = operation.refName

    Replacement.get(refName) match {
      case Some(_) if caretIsInRange(operation)(using editor) =>
        operation.isQualified
      case _ => false
    }
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    val methodCallExpr: ScMethodCall = PsiTreeUtil.getParentOfType(element, classOf[ScMethodCall], false)
    if (methodCallExpr == null || !methodCallExpr.isValid) return

    val (operation, qualifier) = methodCallExpr.getInvokedExpr match {
      case ref@ScReferenceExpression.withQualifier(qualifier) => (ref, qualifier)
      case _ => return
    }
    val argumentExpr = methodCallExpr.args match {
      case ScArgumentExprList(expr) => expr
      case _ => return
    }

    val start = methodCallExpr.getTextRange.getStartOffset
    val diff = editor.getCaretModel.getOffset - operation.nameId.getTextRange.getStartOffset

    import methodCallExpr.projectContext
    val flipped = createFlippedCall(qualifier.getText, operation, argumentExpr)(element)

    val size = flipped.getInvokedExpr.asInstanceOf[ScReferenceExpression].nameId.
      getTextRange.getStartOffset - flipped.getTextRange.getStartOffset

    IntentionPreviewUtils.write { () =>
      methodCallExpr.replaceExpression(flipped, removeParenthesis = true)
      editor.getCaretModel.moveToOffset(start + diff + size)
      PsiDocumentManager.getInstance(project).commitDocument(editor.getDocument)
    }
  }
}

object FlipComparisonInMethodCallExprIntention {
  private val Replacement = Map(
    "equals" -> "equals",
    "==" -> "==",
    "!=" -> "!=",
    "eq" -> "eq",
    "ne" -> "ne",
    ">" -> "<",
    "<" -> ">",
    ">=" -> "<=",
    "<=" -> ">="
  )

  private def createFlippedCall(qualifier: String, operation: ScReferenceExpression, argument: ScExpression)
                               (features: ScalaFeatures)
                               (implicit ctx: ProjectContext): ScMethodCall = {
    val adjustedArgument = argument match {
      case block: ScBlockExpr if block.isEnclosedByColon =>
        val statements = block.statements
        if (statements.sizeIs == 1) statements.head
        else ScalaPsiUtil.convertBlockToBraced(block)
      case _ => argument
    }

    createExpressionFromText(s"(${adjustedArgument.getText}).${Replacement(operation.refName)}($qualifier)", features)
      .asInstanceOf[ScMethodCall]
      .tap { call =>
        call.thisExpr.foreach(stripUnnecessaryParentheses)
        call.args.exprs.foreach(stripUnnecessaryParentheses)
      }
  }

  private def stripUnnecessaryParentheses(expr: ScExpression): Unit = expr match {
    case e: ScParenthesisedExpr if e.isParenthesisRedundant =>
      // if there already were parentheses in the expression before refactoring,
      // then keep one pair when stripping unnecessary parentheses
      e.doStripParentheses(keepOnePair = e.isNestingParenthesis)
    case _ =>
  }
}
