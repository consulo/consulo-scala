package org.jetbrains.plugins.scala.annotator.quickfix

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.localize.LocalizeValue
import consulo.project.Project
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.extensions.ObjectExt
import org.jetbrains.plugins.scala.lang.psi.api.ScalaFile
import org.jetbrains.plugins.scala.lang.psi.impl.source.ScalaCodeFragment
import org.jetbrains.plugins.scala.semantic.ElaborateCodeAction

object ElaborateCodeQuickFix extends LocalQuickFix {
  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("elaborate.code.quick.fix"))

  override def startInWriteAction: Boolean = false

  override def isAvailable(descriptor: ProblemDescriptor): Boolean = {
    val file = descriptor.getFile
    !file.is[ScalaCodeFragment]
  }

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    val editor = descriptor.getEditor
    val file = descriptor.getFile
    new ElaborateCodeAction().perform(project, editor, file.asInstanceOf[ScalaFile])
  }
}
