package org.jetbrains.plugins.scala.annotator.quickfix

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.localize.LocalizeValue
import consulo.webBrowser.BrowserUtil
import consulo.project.Project
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.extensions.ObjectExt
import org.jetbrains.plugins.scala.lang.psi.impl.source.ScalaCodeFragment

object ReportHighlightingErrorQuickFix extends LocalQuickFix {

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("report.highlighting.error.fix"))

  override def startInWriteAction: Boolean = false

  override def isAvailable(descriptor: ProblemDescriptor): Boolean = {
    val file = descriptor.getFile
    if (file.is[ScalaCodeFragment]) return false
    true
  }

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit =
    BrowserUtil.browse("https://youtrack.jetbrains.com/newIssue?project=SCL")

}
