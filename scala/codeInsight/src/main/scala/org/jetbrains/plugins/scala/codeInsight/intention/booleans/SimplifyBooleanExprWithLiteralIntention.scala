package org.jetbrains.plugins.scala
package codeInsight.intention.booleans

import consulo.localize.LocalizeValue
import consulo.annotation.component.ExtensionImpl
import consulo.language.editor.intention.IntentionMetaData

import consulo.language.editor.intention.PsiElementBaseIntentionAction
import org.jetbrains.plugins.scala.compat.codeInsight.intention.preview.IntentionPreviewUtils
import consulo.codeEditor.Editor
import consulo.project.Project
import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.codeInspection.booleans.SimplifyBooleanUtil
import org.jetbrains.plugins.scala.lang.psi.api.expr._

import scala.annotation.tailrec

@ExtensionImpl
@IntentionMetaData(ignoreId = "scala.SimplifyBooleanExprWithLiteralIntention", fileExtensions = Array("scala"), categories = Array("Scala", "Boolean"))
final class SimplifyBooleanExprWithLiteralIntention extends PsiElementBaseIntentionAction {

  import SimplifyBooleanExprWithLiteralIntention._

  override def isAvailable(project: Project, editor: Editor, element: PsiElement): Boolean = {
    findSimplifiableParent(element).exists { expr =>
        val offset = editor.getCaretModel.getOffset
        offset >= expr.getTextRange.getStartOffset && offset <= expr.getTextRange.getEndOffset
    }
  }

  override def invoke(project: Project, editor: Editor, element: PsiElement): Unit = {
     findSimplifiableParent(element) match {
       case Some(expr) =>
         IntentionPreviewUtils.write { () =>
           expr.replaceExpression(SimplifyBooleanUtil.simplify(expr), removeParenthesis = true)
         }
       case _ =>
    }
  }

  def getFamilyName: String = ScalaCodeInsightBundle.message("family.name.simplify.boolean.expression.with.a.literal")

  override def getText: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("simplify.boolean.expression"))
}

object SimplifyBooleanExprWithLiteralIntention {
  @tailrec
  private def findSimplifiableParent(element: PsiElement): Option[ScExpression] = element.getParent match {
    case expr: ScExpression =>
      if (SimplifyBooleanUtil.canBeSimplified(expr)) Some(expr)
      else findSimplifiableParent(expr)
    case _ => None
  }
}
