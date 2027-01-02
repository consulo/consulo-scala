package org.jetbrains.plugins.scala.annotator.createFromUsage

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.codeEditor.Editor
import consulo.project.Project
import consulo.language.psi.{PsiDocumentManager, PsiFile}
import org.jetbrains.plugins.scala.extensions.ObjectExt
import org.jetbrains.plugins.scala.lang.psi.api.ScalaFile
import org.jetbrains.plugins.scala.lang.psi.api.base.ScReference
import org.jetbrains.plugins.scala.lang.psi.impl.source.ScalaCodeFragment
import org.jetbrains.plugins.scala.project.{ProjectContext, ProjectContextOwner}
import org.jetbrains.plugins.scala.statistics.ScalaActionUsagesCollector

abstract class CreateFromUsageQuickFixBase(ref: ScReference)
  extends LocalQuickFix with ProjectContextOwner {

  override implicit val projectContext: ProjectContext = ref

  override def startInWriteAction() = false

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    val editor = descriptor.getEditor
    val file = descriptor.getFile
    PsiDocumentManager.getInstance(project).commitAllDocuments()
    if (!ref.isValid) return

    ScalaActionUsagesCollector.logCreateFromUsage(project)
    invokeInner(project, editor, file)
  }

  protected def invokeInner(project: Project, editor: Editor, file: PsiFile): Unit
}
