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

import consulo.language.editor.hint.HintManager
import consulo.language.editor.intention.preview.IntentionPreviewUtils
import consulo.application.ApplicationManager
import consulo.codeEditor.Editor
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInsight.intention.expression.ConvertParameterToUnderscoreIntention._
import org.jetbrains.plugins.scala.codeInspection.ScalaInspectionBundle
import org.jetbrains.plugins.scala.extensions.PsiElementExt
import org.jetbrains.plugins.scala.lang.psi.api.ScalaRecursiveElementVisitor
import org.jetbrains.plugins.scala.lang.psi.api.base.ScOptionalBracesOwner
import org.jetbrains.plugins.scala.lang.psi.api.expr._
import org.jetbrains.plugins.scala.lang.psi.api.statements.params.ScParameter
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.{createExpressionFromText, createNewLine}

import scala.annotation.tailrec
import scala.collection.mutable
import scala.util.chaining.scalaUtilChainingOps

@ExtensionImpl
final class ConvertParameterToUnderscoreIntention extends ElementIntentionTool {
  override def getId: String = "scala.ConvertParameterToUnderscoreIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupExpressions())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.convertParameterToUnderscoreDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.convertParameterToUnderscoreBefore(), ScalaIntentionLocalize.convertParameterToUnderscoreAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.convert.parameter.to.underscore.section"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) getName else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean =
    Option(PsiTreeUtil.getParentOfType(element, classOf[ScFunctionExpr], false)) match {
      case Some(expr: ScFunctionExpr) =>
        val range = expr.params.getTextRange
        val offset = editor.getCaretModel.getOffset
        range.getStartOffset <= offset && offset <= range.getEndOffset + 3
      case _ =>
        false
    }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    Option(PsiTreeUtil.getParentOfType(element, classOf[ScFunctionExpr], false)) match {
      case Some(expr: ScFunctionExpr) if expr.isValid =>
        createExpressionToIntroduce(expr, withoutParameterTypes = false) match {
          case Right(newExpr) =>
            val added = expr.getParent match {
              case parent: ScOptionalBracesOwner if !expr.startsFromNewLine() && parent.isEnclosedByColon =>
                parent.addAfter(newExpr, expr).tap { _ =>
                  expr.replace(createNewLine()(using project))
                }
              case _ => expr.replace(newExpr)
            }
            editor.getCaretModel.moveToOffset(added.getTextOffset)
          case Left(message) if !ApplicationManager.getApplication.isUnitTestMode && !IntentionPreviewUtils.isIntentionPreviewActive =>
            //noinspection ReferencePassedToNls
            HintManager.getInstance().showErrorHint(editor, message)
          case _ =>
        }
      case _ =>
    }
  }
}

object ConvertParameterToUnderscoreIntention {
  private def seekParams(fun: ScFunctionExpr): Map[String, Int] = {
    val map = new mutable.HashMap[String, Int]()
    var clearMap = false

    fun.accept(new ScalaRecursiveElementVisitor {
      override def visitReferenceExpression(expr: ScReferenceExpression): Unit = {
        expr.resolve() match {
          case p: ScParameter if fun.parameters.contains(p) =>
            if (!map.contains(expr.getText))
              map.put(expr.getText, expr.getTextRange.getStartOffset)
            else
              clearMap = true
          case _ =>
        }
        super.visitReferenceExpression(expr)
      }
    })

    if (clearMap) Map.empty else map.toMap
  }

  @tailrec
  private def isValidExpr(expr: ScExpression, paramCount: Int): Boolean =
    if (ScUnderScoreSectionUtil.underscores(expr).length == paramCount) true
    else expr match {
      case ScBlockExpr.Expressions(head) => isValidExpr(head, paramCount)
      case ScParenthesisedExpr(e) => isValidExpr(e, paramCount)
      case _ => false
    }

  private def isImplicitCorrectOrder(expr: ScFunctionExpr, occurrences: Map[String, Int]): Boolean = {
    var previousOffset = -1
    for (p <- expr.parameters) occurrences.get(p.name) match {
      case Some(offset) if offset >= previousOffset =>
        previousOffset = offset
      case _ =>
        return false
    }
    true
  }

  def createExpressionToIntroduce(expr: ScFunctionExpr, withoutParameterTypes: Boolean): Either[String, ScExpression] = expr.result match {
    case Some(result) =>
      val occurrences = seekParams(expr)
      if (occurrences.isEmpty || occurrences.size != expr.parameters.size)
        Left(ScalaInspectionBundle.message("introduce.implicit.incorrect.count"))
      else if (!isImplicitCorrectOrder(expr, occurrences))
        Left(ScalaInspectionBundle.message("introduce.implicit.incorrect.order"))
      else {
        val buf = new mutable.StringBuilder(result.getText)
        val diff = result.getTextRange.getStartOffset
        for (p <- expr.parameters.reverse) {
          val newParam =
            if (withoutParameterTypes) "_"
            else p.typeElement match {
              case Some(tpe) => s"(_: ${tpe.getText})"
              case None => "_"
            }
          val offset = occurrences(p.name) - diff
          buf.replace(offset, offset + p.name.length, newParam)
        }

        val newExpr = createExpressionFromText(buf.toString, expr)(using expr.getManager)
        if (isValidExpr(newExpr, expr.parameters.length))
          Right(newExpr)
        else
          Left(ScalaInspectionBundle.message("introduce.implicit.not.allowed.here"))
      }
    case None =>
      Left(ScalaInspectionBundle.message("introduce.implicit.not.allowed.here"))
  }
}
