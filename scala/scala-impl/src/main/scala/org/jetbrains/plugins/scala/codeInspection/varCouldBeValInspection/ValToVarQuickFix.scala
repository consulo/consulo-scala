package org.jetbrains.plugins.scala.codeInspection.varCouldBeValInspection

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.localize.LocalizeValue
import consulo.language.editor.inspection.FileModifier
import consulo.project.Project
import consulo.language.psi.PsiFile
import consulo.language.psi.util.PsiTreeUtil
import org.jetbrains.plugins.scala.extensions.ObjectExt
import org.jetbrains.plugins.scala.codeInspection.ScalaInspectionBundle
import org.jetbrains.plugins.scala.lang.psi.api.ScalaFile
import org.jetbrains.plugins.scala.lang.psi.api.statements.ScValue
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createVarFromValDeclaration

final class ValToVarQuickFix(value: ScValue) extends LocalQuickFix {

  override def isAvailable(descriptor: ProblemDescriptor): Boolean = {
    val file = descriptor.getFile
    file.is[ScalaFile]
  }

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    val replacement = createVarFromValDeclaration(value)
    value.replace(replacement)
  }

  override def getName: LocalizeValue = LocalizeValue.of(ScalaInspectionBundle.message("convert.val.to.var"))

  override def startInWriteAction: Boolean = true

  override def getFileModifierForPreview(target: PsiFile): FileModifier =
    new ValToVarQuickFix(PsiTreeUtil.findSameElementInCopy(value, target))
}
