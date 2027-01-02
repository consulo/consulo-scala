package org.jetbrains.plugins.scala.annotator.quickfix

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.localize.LocalizeValue
import consulo.language.editor.inspection.FileModifier
import consulo.application.dumb.DumbAware
import consulo.project.Project
import consulo.language.psi.PsiFile
import consulo.language.psi.util.PsiTreeUtil
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.lang.psi.api.base.literals.ScSymbolLiteral
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory

final class ConvertToExplicitSymbolQuickFix(symbolLiteral: ScSymbolLiteral)
  extends LocalQuickFix
    with DumbAware {
  private val symbolText = symbolLiteral.contentText

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("convert.to.explicit.symbol", symbolText))

  override def isAvailable(descriptor: ProblemDescriptor): Boolean =
    symbolLiteral.isValid

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit =
    if (symbolLiteral.isValid) {
      val newText = s"""Symbol("$symbolText")"""
      symbolLiteral.replace {
        ScalaPsiElementFactory.createExpressionFromText(newText, symbolLiteral)(using project)
      }
    }

  override def startInWriteAction: Boolean = true

  override def getFileModifierForPreview(target: PsiFile): FileModifier =
    new ConvertToExplicitSymbolQuickFix(PsiTreeUtil.findSameElementInCopy(symbolLiteral, target))
}
