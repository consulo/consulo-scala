package org.jetbrains.plugins.scala
package codeInsight
package intention
package argument

import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.Language
import consulo.language.editor.intention.ElementIntentionTool
import consulo.language.editor.intention.IntentionContext
import consulo.language.editor.intention.IntentionExample
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.localize.LocalizeValue
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import consulo.annotation.component.ExtensionImpl

import consulo.codeEditor.Editor
import consulo.application.dumb.DumbAware
import consulo.language.psi.PsiElement
import consulo.language.codeStyle.CodeStyleManager
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes
import org.jetbrains.plugins.scala.lang.psi.ScalaPsiUtil
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScArgumentExprList, ScBlockExpr, ScExpression, ScFunctionExpr, ScUnderscoreSection}
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.{createAnonFunBlockFromFunExpr, createBlockFromExpr}
import org.jetbrains.plugins.scala.util.IntentionAvailabilityChecker

@ExtensionImpl
final class ArgumentToBlockExpressionIntention extends ElementIntentionTool with DumbAware {
  import ArgumentToBlockExpressionIntention.{FunctionExpression, argListForElement}

  override def getId: String = "scala.ArgumentToBlockExpressionIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupArgumentConversion())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.argumentToBlockExpressionDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.argumentToBlockExpressionBefore(), ScalaIntentionLocalize.argumentToBlockExpressionAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.convert.to.block.expression"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) getName else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean =
    elementAndTouchingPrevElement(editor, element).exists { element =>
      IntentionAvailabilityChecker.checkIntention(this, element) &&
        argListForElement(element).exists(list => list.exprs.sizeIs == 1 && !list.exprs.head.is[ScUnderscoreSection])
    }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    elementAndTouchingPrevElement(editor, element)
      .iterator
      .flatMap(argListForElement)
      .nextOption()
      .foreach { list =>
        import list.projectContext
        val exp = list.exprs.head
        val block = exp match {
          case FunctionExpression(fnExpr) => createAnonFunBlockFromFunExpr(fnExpr, element)
          case block: ScBlockExpr => ScalaPsiUtil.convertBlockToBraced(block)
          case _ => createBlockFromExpr(exp, element)
        }
        if (list.isArgsInParens) {
          list.getLastChild.delete()
          list.getFirstChild.replace(block)
          exp.delete()
        } else exp.replace(block)
        CodeStyleManager.getInstance(project).reformat(list)
      }
  }
}

object ArgumentToBlockExpressionIntention {
  private def argListForElement(element: PsiElement): Option[ScArgumentExprList] = element match {
    case ElementType(ScalaTokenTypes.tCOLON) & ChildOf((block: ScBlockExpr) & ChildOf(argList: ScArgumentExprList)) =>
      Option.when(block.firstChildNotWhitespaceComment.contains(element))(argList)
    case ChildOf(list: ScArgumentExprList) => Some(list)
    case _ => None
  }

  private object FunctionExpression {
    def unapply(expr: ScExpression): Option[ScFunctionExpr] = expr match {
      case fnExpr: ScFunctionExpr => Some(fnExpr)
      case block: ScBlockExpr if block.exprs.sizeIs == 1 =>
        block.exprs.headOption.filterByType[ScFunctionExpr]
      case _ => None
    }
  }
}
