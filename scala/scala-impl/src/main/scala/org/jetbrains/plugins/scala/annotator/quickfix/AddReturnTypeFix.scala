package org.jetbrains.plugins.scala.annotator.quickfix

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.localize.LocalizeValue
import consulo.language.editor.inspection.FileModifier
import consulo.project.Project
import consulo.language.psi.PsiFile
import consulo.language.psi.util.PsiTreeUtil
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInsight.intention.types.AddOnlyStrategy
import org.jetbrains.plugins.scala.lang.psi.api.statements.ScFunctionDefinition
import org.jetbrains.plugins.scala.lang.psi.types.ScType

final class AddReturnTypeFix(fun: ScFunctionDefinition, tp: ScType) extends LocalQuickFix {
  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("add.return.type"))

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    val editor = descriptor.getEditor
    new AddOnlyStrategy(Option(editor)).addTypeAnnotation(tp, fun.getParent, fun.parameterList)
  }

  override def startInWriteAction(): Boolean = true

  override def isAvailable(descriptor: ProblemDescriptor): Boolean = fun.returnTypeElement.isEmpty

  override def getFileModifierForPreview(target: PsiFile): FileModifier =
    new AddReturnTypeFix(PsiTreeUtil.findSameElementInCopy(fun, target), tp)
}
