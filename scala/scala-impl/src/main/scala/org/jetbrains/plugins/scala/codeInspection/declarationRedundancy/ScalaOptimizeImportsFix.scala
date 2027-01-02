package org.jetbrains.plugins.scala.codeInspection.declarationRedundancy

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.java.analysis.impl.localize.JavaQuickFixLocalize
import consulo.language.editor.localize.CodeInsightLocalize
import consulo.language.editor.refactoring.ImportOptimizer
import consulo.localize.LocalizeValue
import consulo.project.DumbService
import consulo.language.editor.intention.preview.IntentionPreviewInfo
import consulo.language.editor.intention.{HighPriorityAction, LowPriorityAction}
import consulo.fileEditor.util.FileContentUtil
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInspection.ScalaInspectionBundle
import org.jetbrains.plugins.scala.extensions.{PsiFileExt, executeWriteActionCommand, inReadAction}
import consulo.project.Project
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyle
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyleSettings
import org.jetbrains.plugins.scala.settings.ScalaApplicationSettings

import scala.jdk.CollectionConverters._

sealed abstract class ScalaOptimizeImportsFixBase extends LocalQuickFix {

  override final def startInWriteAction: Boolean = false

  override def isAvailable(descriptor: ProblemDescriptor): Boolean = {
    val file = descriptor.getFile
    file.hasScalaPsi
  }

  /**
   * OptimizeImportsProcessor will select a suitable import optimizer, handling Play2 templates
   *
   * @param file Any parallel psi file
   */
  // upstream: new OptimizeImportsProcessor(project, file).run() (internal in Consulo)
  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    val file = descriptor.getFile
    if (DumbService.isDumb(project)) return

    val runnables = inReadAction {
      for {
        optimizer <- ImportOptimizer.forFile(file).asScala.toSeq
        psiFile <- file.getViewProvider.getAllFiles.asScala
        if optimizer.supports(psiFile)
      } yield optimizer.processFile(psiFile)
    }
    if (runnables.nonEmpty)
      executeWriteActionCommand(CodeInsightLocalize.processOptimizeImports().get)(runnables.foreach(_.run()))(using project)
  }
}

final class ScalaOptimizeImportsFix extends ScalaOptimizeImportsFixBase with HighPriorityAction {

  override def getName: LocalizeValue = JavaQuickFixLocalize.optimizeImportsFix()

  override def generatePreview(project: Project, previewDescriptor: ProblemDescriptor): IntentionPreviewInfo =
    IntentionPreviewInfo.EMPTY
}

final class ScalaEnableOptimizeImportsOnTheFlyFix extends ScalaOptimizeImportsFixBase {

  override def getName: LocalizeValue = JavaQuickFixLocalize.enableOptimizeImportsOnTheFly()

  override def isAvailable(descriptor: ProblemDescriptor): Boolean =
    !ScalaApplicationSettings.getInstance().OPTIMIZE_IMPORTS_ON_THE_FLY &&
      super.isAvailable(descriptor)

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    ScalaApplicationSettings.getInstance().OPTIMIZE_IMPORTS_ON_THE_FLY = true
    super.applyFix(project, descriptor)
  }

  override def generatePreview(project: Project, previewDescriptor: ProblemDescriptor): IntentionPreviewInfo =
    IntentionPreviewInfo.EMPTY
}

final class MarkImportAsAlwaysUsed(importText: String) extends LocalQuickFix with LowPriorityAction {

  override def getName: LocalizeValue = LocalizeValue.of(ScalaInspectionBundle.message("mark.import.as.always.used.in.this.project"))

  override def startInWriteAction: Boolean = true

  override def isAvailable(descriptor: ProblemDescriptor): Boolean = {
    val project = descriptor.getProject
    importText.contains(".") && !ScalaCodeStyleSettings.getInstance(project).isAlwaysUsedImport(importText)
  }

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    val file = descriptor.getFile
    val settings = ScalaCodeStyleSettings.getInstance(project)
    settings.values.set(ScalaCodeStyle.ALWAYS_USED_IMPORTS, (settings.getAlwaysUsedImports ++ Array(importText)).sorted.toList.asJava)
    // files parsed before have the old value
    settings.getContainer.getModificationTracker.incModificationCount()
    FileContentUtil.reparseFiles(project, Seq(file.getVirtualFile).asJava, true)
  }

  override def generatePreview(project: Project, previewDescriptor: ProblemDescriptor): IntentionPreviewInfo = {
    val settings = ScalaCodeStyleSettings.getInstance(project)
    val updatedList: java.util.List[String] = (settings.getAlwaysUsedImports ++ Array(importText)).sorted.toList.asJava
    IntentionPreviewInfo.addListOption(updatedList, importText,
      ScalaBundle.message("imports.panel.imports.always.marked.as.used"))
  }
}
