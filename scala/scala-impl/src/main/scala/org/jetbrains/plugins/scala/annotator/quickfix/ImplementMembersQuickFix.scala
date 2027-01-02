package org.jetbrains.plugins.scala.annotator.quickfix

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.localize.LocalizeValue
import consulo.project.Project
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.ScTemplateDefinition
import org.jetbrains.plugins.scala.overrideImplement.ScalaOIUtil

final class ImplementMembersQuickFix(clazz: ScTemplateDefinition) extends LocalQuickFix {
  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("implement.members.fix"))
  override def startInWriteAction: Boolean = false

  override def isAvailable(descriptor: ProblemDescriptor): Boolean = {
    val file = descriptor.getFile
    clazz.isValid && file.isWritable
  }

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    val editor = descriptor.getEditor
    ScalaOIUtil.invokeOverrideImplement(clazz, isImplement = true, methodName = None)(using project, editor)
  }

}
