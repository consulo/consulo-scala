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
import consulo.document.util.TextRange
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiDocumentManager, PsiElement}
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.expr._
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createExpressionFromText

import scala.annotation.tailrec

@ExtensionImpl
final class ReplaceEqualsOrEqualityInMethodCallExprIntention extends ElementIntentionTool with DumbAware {
  import ReplaceEqualsOrEqualityInMethodCallExprIntention._

  override def getId: String = "scala.ReplaceEqualsOrEqualityInMethodCallExprIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupBoolean())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.replaceEqualsOrEqualityInMethodCallExprDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.replaceEqualsOrEqualityInMethodCallExprBefore(), ScalaIntentionLocalize.replaceEqualsOrEqualityInMethodCallExprAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.replace.equals.or.equality.in.method.call.expression"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue = {
    val editor = context.editor
    val methodCallExpr: ScMethodCall = PsiTreeUtil.getParentOfType(element, classOf[ScMethodCall], false)
    if (methodCallExpr == null) return null

    if (!methodCallExpr.getInvokedExpr.is[ScReferenceExpression]) return null

    val invokedExpression: ScReferenceExpression = methodCallExpr.getInvokedExpr.asInstanceOf[ScReferenceExpression]

    val oper = invokedExpression.nameId.getText
    if (!replaceOper.contains(oper)) return null

    val range: TextRange = invokedExpression.nameId.getTextRange
    val offset = editor.getCaretModel.getOffset
    if (range.getStartOffset > offset || range.getEndOffset < offset) return null

    if (invokedExpression.isQualified) LocalizeValue.of(ScalaCodeInsightBundle.message("replace.operator.with.replacement", oper, replaceOper(oper))) else null
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    val methodCallExpr: ScMethodCall = PsiTreeUtil.getParentOfType(element, classOf[ScMethodCall], false)
    if (methodCallExpr == null || !methodCallExpr.isValid) return

    val scReferenceExpression: ScReferenceExpression = methodCallExpr.getInvokedExpr.asInstanceOf[ScReferenceExpression]
    val oper = scReferenceExpression.nameId.getText
    val desiredOper: String = replaceOper(oper)

    val convertedExpr: String = convertExpression(methodCallExpr, scReferenceExpression, desiredOper)

    val newMethodCallExpr = createExpressionFromText(convertedExpr, element)(using element.getManager)

    IntentionPreviewUtils.write { () =>
      val newExpr = methodCallExpr.replaceExpression(newMethodCallExpr, removeParenthesis = true)
      editor.getCaretModel.moveToOffset(findCaretOffset(newExpr))
      PsiDocumentManager.getInstance(project).commitDocument(editor.getDocument)
    }
  }
}

object ReplaceEqualsOrEqualityInMethodCallExprIntention {
  private val replaceOper = Map("equals" -> "==", "==" -> "equals")

  @tailrec
  private def findCaretOffset(expr: ScExpression): Int = expr match {
    case ScParenthesisedExpr(inner) => findCaretOffset(inner)
    case ScInfixExpr(_, op, _) => op.getTextRange.getStartOffset
    case ScMethodCall(ref: ScReferenceExpression, _) => ref.nameId.getTextRange.getStartOffset
    case _ => expr.getTextRange.getStartOffset
  }

  private def convertExpression(methodCallExpr: ScMethodCall, scReferenceExpression: ScReferenceExpression, desiredOper: String): String = {
    val methodCallArgs: ScArgumentExprList = methodCallExpr.args
    val methodCallArgsText: String = methodCallArgs.getText

    val suffix = if (desiredOper == "==") {
      val processArgs =
        //accounts for tuples
        if (methodCallArgs.getChildren.length == 1) methodCallArgsText.drop(1).dropRight(1)
        else methodCallArgsText

      s" $desiredOper $processArgs"
    } else s".$desiredOper$methodCallArgsText"

    scReferenceExpression.qualifier.get.getText + suffix
  }
}
