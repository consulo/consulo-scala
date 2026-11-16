package org.jetbrains.plugins.scala
package codeInsight
package intention
package booleans

import consulo.localize.LocalizeValue
import consulo.annotation.component.ExtensionImpl
import consulo.language.editor.intention.IntentionMetaData

import consulo.language.editor.intention.PsiElementBaseIntentionAction
import org.jetbrains.plugins.scala.compat.codeInsight.intention.preview.IntentionPreviewUtils
import consulo.codeEditor.Editor
import consulo.application.dumb.DumbAware
import consulo.project.Project
import consulo.document.util.TextRange
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiDocumentManager, PsiElement}
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.expr._
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createExpressionFromText

import scala.annotation.tailrec

@ExtensionImpl
@IntentionMetaData(ignoreId = "scala.ReplaceEqualsOrEqualityInMethodCallExprIntention", fileExtensions = Array("scala"), categories = Array("Scala", "Boolean"))
final class ReplaceEqualsOrEqualityInMethodCallExprIntention extends PsiElementBaseIntentionAction with DumbAware {

  import ReplaceEqualsOrEqualityInMethodCallExprIntention._

  override def isAvailable(project: Project, editor: Editor, element: PsiElement): Boolean = {
    val methodCallExpr: ScMethodCall = PsiTreeUtil.getParentOfType(element, classOf[ScMethodCall], false)
    if (methodCallExpr == null) return false

    if (!methodCallExpr.getInvokedExpr.is[ScReferenceExpression]) return false

    val invokedExpression: ScReferenceExpression = methodCallExpr.getInvokedExpr.asInstanceOf[ScReferenceExpression]

    val oper = invokedExpression.nameId.getText
    if (!replaceOper.contains(oper)) return false

    val range: TextRange = invokedExpression.nameId.getTextRange
    val offset = editor.getCaretModel.getOffset
    if (range.getStartOffset > offset || range.getEndOffset < offset) return false

    setText(LocalizeValue.of(ScalaCodeInsightBundle.message("replace.operator.with.replacement", oper, replaceOper(oper))))

    invokedExpression.isQualified
  }

  override def invoke(project: Project, editor: Editor, element: PsiElement): Unit = {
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

  def getFamilyName: String = ScalaCodeInsightBundle.message("family.name.replace.equals.or.equality.in.method.call.expression")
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
