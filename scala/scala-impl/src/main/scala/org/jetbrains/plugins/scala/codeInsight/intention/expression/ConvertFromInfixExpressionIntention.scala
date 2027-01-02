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

import consulo.codeEditor.Editor
import consulo.application.dumb.DumbAware
import consulo.document.util.TextRange
import consulo.language.psi.PsiElement
import consulo.language.psi.util.PsiTreeUtil
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInspection.quickfix.ConvertFromInfixExpressionQuickFix
import org.jetbrains.plugins.scala.lang.psi.api.expr._

@ExtensionImpl
class ConvertFromInfixExpressionIntention extends ElementIntentionTool with DumbAware {
  override def getId: String = "scala.ConvertFromInfixExpressionIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupExpressions())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.convertFromInfixExpressionDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.convertFromInfixExpressionBefore(), ScalaIntentionLocalize.convertFromInfixExpressionAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.convert.from.infix.expression"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) getName else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean = {
    val infixExpr = PsiTreeUtil.getParentOfType(element, classOf[ScInfixExpr], false)
    if (infixExpr == null) return false
    val range: TextRange = infixExpr.operation.nameId.getTextRange
    val offset = editor.getCaretModel.getOffset
    range.getStartOffset <= offset && offset <= range.getEndOffset
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val infixExpr = PsiTreeUtil.getParentOfType(element, classOf[ScInfixExpr], false)
    if (infixExpr == null || !infixExpr.isValid) return

    val quickFix = new ConvertFromInfixExpressionQuickFix(infixExpr)
    quickFix.applyFix(context.project, context.createDescriptor(quickFix))
  }
}
