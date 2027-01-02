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
import org.jetbrains.plugins.scala.extensions.{IteratorExt, ObjectExt, PsiElementExt}
import org.jetbrains.plugins.scala.lang.psi.api.expr._

@ExtensionImpl
final class DeMorganLawIntention extends ElementIntentionTool with DumbAware {
  import DeMorganLawIntention._

  override def getId: String = "scala.DeMorganLawIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupBoolean())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.deMorganLawDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.deMorganLawBefore(), ScalaIntentionLocalize.deMorganLawAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.demorgan.law"))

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
    val infixExpr@ScInfixExpr(_, op, _) = PsiTreeUtil.getParentOfType(element, classOf[ScInfixExpr], false): @unchecked
    val targetOpName = op.refName
    val upperMostInfixExpr: ScInfixExpr = infixExpr
      .withParents
      .takeWhile(_.is[ScInfixExpr])
      .filterByType[ScInfixExpr]
      .takeWhile(_.operation.refName == targetOpName)
      .lastOption.get
    if (upperMostInfixExpr == null || !upperMostInfixExpr.isValid) return

    def inner(expr: ScExpression): String = expr match {
      case infix@ScInfixExpr(left, op, right) if op.refName == targetOpName =>
        val (wsLeftOrg, wsRightOrg) = infixWhitespaces(infix)
        val leftR = inner(left)
        val rightR = inner(right)
        val wsLeft = if (wsLeftOrg.isEmpty) " " else wsLeftOrg
        val wsRight = if (wsRightOrg.isEmpty) " " else wsRightOrg

        s"${leftR}$wsLeft${Replacement(targetOpName)}$wsRight${rightR}"
      case _ => negate(expr)
    }

    negateAndValidateExpression(upperMostInfixExpr, inner(upperMostInfixExpr))(using project, editor)
  }
}

object DeMorganLawIntention {
  private val Replacement = Map("" +
    "&&" -> "||",
    "||" -> "&&"
  )

  private def infixWhitespaces(infix: ScInfixExpr): (String, String) = {
    def followingWhitespace(element: PsiElement): String =
      element.nextSiblings.takeWhile(_.isWhitespaceOrComment).map(_.getText).mkString

    followingWhitespace(infix.left) -> followingWhitespace(infix.operation)
  }
}
