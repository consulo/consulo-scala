package org.jetbrains.plugins.scala
package codeInsight.intention.booleans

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
import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.codeInspection.booleans.SimplifyBooleanUtil
import org.jetbrains.plugins.scala.lang.psi.api.expr._

import scala.annotation.tailrec

@ExtensionImpl
final class SimplifyBooleanExprWithLiteralIntention extends ElementIntentionTool {
  import SimplifyBooleanExprWithLiteralIntention._

  override def getId: String = "scala.SimplifyBooleanExprWithLiteralIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupBoolean())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.simplifyBooleanExprWithLiteralDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.simplifyBooleanExprWithLiteralBefore(), ScalaIntentionLocalize.simplifyBooleanExprWithLiteralAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.simplify.boolean.expression.with.a.literal"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) LocalizeValue.of(ScalaCodeInsightBundle.message("simplify.boolean.expression")) else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean = {
    findSimplifiableParent(element).exists { expr =>
        val offset = editor.getCaretModel.getOffset
        offset >= expr.getTextRange.getStartOffset && offset <= expr.getTextRange.getEndOffset
    }
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
     findSimplifiableParent(element) match {
       case Some(expr) =>
         IntentionPreviewUtils.write { () =>
           expr.replaceExpression(SimplifyBooleanUtil.simplify(expr), removeParenthesis = true)
         }
       case _ =>
    }
  }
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
