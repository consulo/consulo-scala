package org.jetbrains.plugins.scala.annotator.quickfix

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.localize.LocalizeValue
import consulo.project.Project
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.annotator.TypeMismatchHints
import org.jetbrains.plugins.scala.extensions.ObjectExt
import org.jetbrains.plugins.scala.lang.psi.impl.source.ScalaCodeFragment
import org.jetbrains.plugins.scala.settings.ScalaProjectSettings

private[annotator] object EnableTypeMismatchHints extends LocalQuickFix {

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.enable.type.mismatch.hints"))

  override def startInWriteAction = false

  override def isAvailable(descriptor: ProblemDescriptor): Boolean = {
    val project = descriptor.getProject
    val file = descriptor.getFile
    !file.is[ScalaCodeFragment] && !ScalaProjectSettings.in(project).isTypeMismatchHints
  }

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    ScalaProjectSettings.in(project).setTypeMismatchHints(true)
    TypeMismatchHints.refreshIn(project)
  }
}