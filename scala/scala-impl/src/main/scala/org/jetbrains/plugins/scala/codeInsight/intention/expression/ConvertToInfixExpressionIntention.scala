package org.jetbrains.plugins.scala.codeInsight.intention.expression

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
import consulo.document.util.TextRange
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiDocumentManager, PsiElement}
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInsight.intention.expression.ConvertToInfixExpressionIntention.{createInfix, qualifiedRef}
import org.jetbrains.plugins.scala.extensions.ParenthesizedElement.Ops
import org.jetbrains.plugins.scala.extensions.{ElementText, ObjectExt}
import org.jetbrains.plugins.scala.lang.psi.ScalaPsiUtil
import org.jetbrains.plugins.scala.lang.psi.api.expr._
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createExpressionFromText
import org.jetbrains.plugins.scala.util.IntentionAvailabilityChecker

@ExtensionImpl
final class ConvertToInfixExpressionIntention extends ElementIntentionTool with DumbAware {
  override def getId: String = "scala.ConvertToInfixExpressionIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupExpressions())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.convertToInfixExpressionDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.convertToInfixExpressionBefore(), ScalaIntentionLocalize.convertToInfixExpressionAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.convert.to.infix.expression"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) getName else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean = {
    if (!IntentionAvailabilityChecker.checkIntention(this, element)) return false
    val methodCallExpr: ScMethodCall = PsiTreeUtil.getParentOfType(element, classOf[ScMethodCall], false)
    if (methodCallExpr == null) return false
    val referenceExpr = qualifiedRef(methodCallExpr) match {
      case Some(ref) => ref
      case _ => return false
    }

    val range: TextRange = referenceExpr.nameId.getTextRange
    val offset = editor.getCaretModel.getOffset
    range.getStartOffset <= offset && offset <= range.getEndOffset
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    val methodCallExpr: ScMethodCall = PsiTreeUtil.getParentOfType(element, classOf[ScMethodCall], false)
    if (methodCallExpr == null || !methodCallExpr.isValid) return

    val referenceExpr = qualifiedRef(methodCallExpr) match {
      case Some(ref) => ref
      case _ => return
    }

    val start = methodCallExpr.getTextRange.getStartOffset
    val diff = editor.getCaretModel.getOffset - referenceExpr.nameId.getTextRange.getStartOffset

    createInfix(methodCallExpr).foreach { infix =>
      val size = infix.operation.nameId.getTextRange.getStartOffset - infix.getTextRange.getStartOffset

      IntentionPreviewUtils.write { () =>
        methodCallExpr.replaceExpression(infix, removeParenthesis = true)
        editor.getCaretModel.moveToOffset(start + diff + size)
        PsiDocumentManager.getInstance(project).commitDocument(editor.getDocument)
      }
    }
  }
}

object ConvertToInfixExpressionIntention {
  private def qualifiedRef(call: ScMethodCall): Option[ScReferenceExpression] =
    call.getInvokedExpr match {
      case ref: ScReferenceExpression =>
        Option.when(ref.isQualified)(ref)
      case call: ScGenericCall => // if the expression has type args
        call.referencedExpr
          .asOptionOf[ScReferenceExpression]
          .filter(_.isQualified)
      case _ => None
    }

  private def createInfix(call: ScMethodCall): Option[ScInfixExpr] = {
    qualifiedRef(call) match {
      case Some(referenceExpr@ScReferenceExpression.withQualifier(qualifier)) =>
        import call.projectContext

        val qualifierText = qualifier.getText
        val refText = referenceExpr.nameId.getText

        val (operationText, argumentsFirst) = call.getInvokedExpr match {
          case call: ScGenericCall =>
            (refText + call.typeArgs.getText, false)
          case ElementText(text) =>
            (refText, text.endsWith(":"))
        }

        val argumentsText = (call.args match {
          case ScArgumentExprList(expr) =>
            expr match {
              case block: ScBlockExpr if block.isEnclosedByColon =>
                val statements = block.statements
                if (statements.sizeIs == 1) statements.head
                else ScalaPsiUtil.convertBlockToBraced(block)
              case _ => expr
            }
          case args => args
        }).getText

        val text =
          if (argumentsFirst)
            s"($argumentsText) $operationText ($qualifierText)"
          else
            s"($qualifierText) $operationText ($argumentsText)"

        createExpressionFromText(text, call)
          .asOptionOf[ScInfixExpr]
          .map { infix =>
            stripUnnecessaryParentheses(infix.left)
            stripUnnecessaryParentheses(infix.right)
            infix
          }
      case _ => None
    }
  }

  private def stripUnnecessaryParentheses(expr: ScExpression): Unit = expr match {
    case e: ScParenthesisedExpr if e.isParenthesisRedundant =>
      // Even if isParenthesisRedundant is true, it can be false on the innermost
      // element in case parentheses are nested.
      // E.g. `((for (i <- 1 to 100) yield i))` - true
      // but   `(for (i <- 1 to 100) yield i)`  - false.
      // See SCL-23735
      e.doStripParentheses(keepOnePair = e.isNestingParenthesis) match {
        // Remove the last level of parentheses if it is in fact redundant
        case e: ScParenthesisedExpr if e.isParenthesisRedundant =>
          e.doStripParentheses()
        case _ =>
      }
    case _ =>
  }
}
