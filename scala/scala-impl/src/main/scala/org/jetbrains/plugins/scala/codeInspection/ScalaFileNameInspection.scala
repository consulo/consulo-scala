package org.jetbrains.plugins.scala.codeInspection

import consulo.annotation.component.ExtensionImpl
import consulo.language.Language
import consulo.language.editor.rawHighlight.HighlightDisplayLevel
import consulo.localize.LocalizeValue
import org.jetbrains.plugins.scala.api.ScalaLanguage

import org.jetbrains.plugins.scala.compat.codeInsight.intention.preview.{IntentionPreviewInfo, IntentionPreviewUtils}
import consulo.language.editor.inspection.scheme.InspectionManager
import consulo.language.editor.inspection.{LocalInspectionTool, LocalQuickFix, ProblemDescriptor, ProblemHighlightType}
import consulo.language.editor.scratch.ScratchUtil
import consulo.language.inject.InjectedLanguageManager
import consulo.project.Project
import consulo.language.psi.FileContextUtil
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiFile, PsiNamedElement}
import consulo.language.editor.refactoring.RefactoringFactory
import consulo.language.editor.refactoring.rename.RenameProcessor
import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.console.ScalaLanguageConsoleUtils
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.ScalaFile
import org.jetbrains.plugins.scala.lang.psi.api.base.literals.ScStringLiteral
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.{ScGivenDefinition, ScObject, ScTypeDefinition, ScTypeDefinitionLike}
import org.jetbrains.plugins.scala.lang.refactoring.util.ScalaNamesUtil
import org.jetbrains.plugins.scala.util.IntentionAvailabilityChecker

@ExtensionImpl
final class ScalaFileNameInspection extends LocalInspectionTool {
  override def getDisplayName: LocalizeValue = LocalizeValue.of(ScalaInspectionBundle.message("fileName.does.not.match"))

  override def getGroupDisplayName: LocalizeValue = LocalizeValue.of(ScalaInspectionBundle.message("group.general"))

  override def getDefaultLevel: HighlightDisplayLevel = HighlightDisplayLevel.WARNING

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  import ProblemDescriptor.EMPTY_ARRAY
  import ScalaFileNameInspection._

  override def checkFile(file: PsiFile,
                         manager: InspectionManager,
                         isOnTheFly: Boolean): Array[ProblemDescriptor] = file match {
    case scalaFile: ScalaFile if canHaveErrors(scalaFile) =>
      val virtualFileName = scalaFile.getVirtualFile.getNameWithoutExtension
      findSuspiciousTypeDefinitions(scalaFile, virtualFileName)
        .map { createDescriptor(manager, scalaFile, virtualFileName, _, isOnTheFly) }
        .toArray
    case _ =>
      EMPTY_ARRAY
  }

  private def canHaveErrors(scalaFile: ScalaFile): Boolean =
    !ScalaLanguageConsoleUtils.isConsole(scalaFile) &&
      IntentionAvailabilityChecker.checkInspection(this, scalaFile) &&
      !InjectedLanguageManager.getInstance(scalaFile.getProject).isInjectedFragment(scalaFile) &&
      !scalaFile.isWorksheetFile &&
      // Mill build files often have elements that differ from the file name
      !scalaFile.isMillFile &&
      Option(scalaFile.getVirtualFile).isDefined &&
      !ScratchUtil.isScratch(scalaFile.getVirtualFile) &&
      !FileContextUtil.getFileContext(scalaFile).is[ScStringLiteral]

  private def findSuspiciousTypeDefinitions(scalaFile: ScalaFile, virtualFileName: String): Seq[ScTypeDefinitionLike] = {
    val members = scalaFile.members
    val typeDefinitions: Seq[ScTypeDefinitionLike] = members.collect {
      case td: ScTypeDefinitionLike if td.canHaveCompanion => td
    }.filter {
      case g: ScGivenDefinition if g.nameElement.isEmpty => false
      case _ => true
    }
    if (members.size != typeDefinitions.size)
      Seq.empty
    else if (typeDefinitions.size > 2)
      Seq.empty
    else if (typeDefinitions.exists { p => ScalaNamesUtil.equivalent(p.name, virtualFileName) })
      Seq.empty
    else if (scalaFile.name == "package.scala" && typeDefinitions.exists {
      case scalaObject: ScObject if scalaObject.isPackageObject => true
      case _ => false
    })
      Seq.empty
    else {
      val suspicious = typeDefinitions.filter { p => !ScalaNamesUtil.equivalent(p.name, virtualFileName) }
      if (suspicious.size == 2 && suspicious.head.name != suspicious(1).name)
        Seq.empty
      else
        suspicious
    }
  }

  private def createDescriptor(manager: InspectionManager, scalaFile: ScalaFile, virtualFileName: String, td: ScTypeDefinitionLike, isOnTheFly: Boolean) = {
    val localQuickFixes = Array[LocalQuickFix](
      new RenameTypeDefinitionQuickFix(td, virtualFileName),
      new RenameFileQuickFix(scalaFile, td.name + "." + ScalaFileType.INSTANCE.getDefaultExtension)
    )

    manager.createProblemDescriptor(
      Option(td.nameId).getOrElse(td),
      getDisplayName.get,
      isOnTheFly,
      localQuickFixes,
      ProblemHighlightType.GENERIC_ERROR_OR_WARNING
    )
  }
}

object ScalaFileNameInspection {
  private abstract sealed class RenameQuickFixBase[T <: PsiNamedElement](element: T,
                                                                         name: String,
                                                                         override final val getFamilyName: String)
    extends AbstractFixOnPsiElement(
      ScalaInspectionBundle.message("fileName.rename.text", getFamilyName, element.name, name),
      element
    ) {

    override protected final def doApplyFix(element: T)
                                           (implicit project: Project): Unit = invokeLater {
      onElement(element)
    }

    protected def onElement(element: T)
                           (implicit project: Project): Unit
  }

  private final class RenameTypeDefinitionQuickFix(td: ScTypeDefinitionLike, name: String)
    extends RenameQuickFixBase(td, name, ScalaInspectionBundle.message("fileName.rename.class")) {

    override protected def onElement(td: ScTypeDefinitionLike)
                                    (implicit project: Project): Unit =
      RefactoringFactory.getInstance(project).createRename(td, name).run()

    def generatePreview(project: Project, previewDescriptor: ProblemDescriptor): IntentionPreviewInfo = {
      val typeDef = PsiTreeUtil.getParentOfType(previewDescriptor.getPsiElement, classOf[ScTypeDefinition])
      if (typeDef == null) IntentionPreviewInfo.EMPTY
      else {
        typeDef.setName(name)
        IntentionPreviewInfo.DIFF
      }
    }
  }

  private final class RenameFileQuickFix(file: ScalaFile, name: String)
    extends RenameQuickFixBase(file, name, ScalaInspectionBundle.message("fileName.rename.file")) {

    override protected def onElement(file: ScalaFile)
                                    (implicit project: Project): Unit =
      new RenameProcessor(project, file, name, false, false).run()

    def generatePreview(project: Project, previewDescriptor: ProblemDescriptor): IntentionPreviewInfo = {
      val file = previewDescriptor.getPsiElement.getContainingFile
      if (file == null) return IntentionPreviewInfo.EMPTY

      val originalFile = IntentionPreviewUtils.getOriginalFile(file)
      val fileForPreview = if (originalFile == null) file else originalFile
      if (fileForPreview.getVirtualFile == null) return IntentionPreviewInfo.EMPTY

      IntentionPreviewInfo.rename(fileForPreview, name)
    }
  }
}
