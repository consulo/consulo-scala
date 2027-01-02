package org.jetbrains.plugins.scala.codeInspection.caseClassParamInspection

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.localize.LocalizeValue
import consulo.language.editor.inspection.FileModifier
import consulo.application.dumb.DumbAware
import consulo.project.Project
import consulo.language.psi.PsiFile
import consulo.language.codeStyle.CodeStyleManager
import consulo.language.psi.util.PsiTreeUtil
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInspection.{AbstractFixOnPsiElement, ScalaInspectionBundle}
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScForBinding, ScGenerator}
import org.jetbrains.plugins.scala.lang.psi.api.statements.params.ScClassParameter

final class RemoveValQuickFix(param: ScClassParameter)
  extends AbstractFixOnPsiElement(ScalaBundle.message("remove.val"), param)
    with DumbAware {
  override protected def doApplyFix(p: ScClassParameter)
                                   (implicit project: Project): Unit = {
    p.findChildrenByType(ScalaTokenTypes.kVAL).foreach(_.delete())
    CodeStyleManager.getInstance(p.getProject).reformatText(p.getContainingFile,
      p.getModifierList.getTextRange.getStartOffset,
      p.getModifierList.getTextRange.getEndOffset)
  }
}

final class RemoveValFromForBindingIntentionAction(forBinding: ScForBinding) extends LocalQuickFix with DumbAware {
  override def getName: LocalizeValue = LocalizeValue.of(ScalaInspectionBundle.message("remove.unnecessary.val"))

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    if (!forBinding.isValid) return
    forBinding.findChildrenByType(ScalaTokenTypes.kVAL).foreach(_.delete())
  }

  override def startInWriteAction(): Boolean = true

  override def getFileModifierForPreview(target: PsiFile): FileModifier =
    new RemoveValFromForBindingIntentionAction(PsiTreeUtil.findSameElementInCopy(forBinding, target))
}

final class RemoveValFromGeneratorIntentionAction(generator: ScGenerator) extends LocalQuickFix {

  override def getName: LocalizeValue = LocalizeValue.of(ScalaInspectionBundle.message("remove.unnecessary.val"))

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    if (!generator.isValid) return
    generator.findChildrenByType(ScalaTokenTypes.kVAL).foreach(_.delete())
  }

  override def startInWriteAction() = true

  override def getFileModifierForPreview(target: PsiFile): FileModifier =
    new RemoveValFromGeneratorIntentionAction(PsiTreeUtil.findSameElementInCopy(generator, target))
}
