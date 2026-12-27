package org.jetbrains.plugins.scala.codeInspection.relativeImports

import consulo.annotation.component.ExtensionImpl
import consulo.language.Language
import consulo.language.editor.rawHighlight.HighlightDisplayLevel
import org.jetbrains.plugins.scala.api.ScalaLanguage

import consulo.localize.LocalizeValue
import consulo.language.editor.intention.preview.IntentionPreviewInfo
import consulo.language.editor.inspection.{LocalInspectionTool, LocalQuickFix, ProblemDescriptor, ProblemsHolder}
import consulo.project.Project
import consulo.language.psi.{PsiElementVisitor, PsiFile, PsiPackage}
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInspection.{AbstractFixOnPsiElement, PsiElementVisitorSimple, ScalaInspectionBundle}
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyle
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyleSettings
import org.jetbrains.plugins.scala.lang.psi.api.base.ScStableCodeReference
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.imports.ScImportExpr
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.ScObject
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createReferenceFromText
import org.jetbrains.plugins.scala.util.IntentionAvailabilityChecker

import scala.annotation.tailrec
import scala.collection.mutable.ArrayBuffer

@ExtensionImpl
class RelativeImportInspection extends LocalInspectionTool {
  override def getDisplayName: LocalizeValue = LocalizeValue.of(ScalaInspectionBundle.message("displayname.relative.import"))

  override def getGroupDisplayName: LocalizeValue = LocalizeValue.of(ScalaInspectionBundle.message("group.general"))

  override def getDefaultLevel: HighlightDisplayLevel = HighlightDisplayLevel.WARNING

  override def isEnabledByDefault: Boolean = false

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  import org.jetbrains.plugins.scala.codeInspection.relativeImports.RelativeImportInspection.qual

  override def isAvailableForFile(file: PsiFile): Boolean =
    IntentionAvailabilityChecker.checkInspection(this, file)

  override def buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor = PsiElementVisitorSimple(holder) {
    case ScImportExpr.qualifier(qualifier) =>
      val q = qual(qualifier)
      val resolve = q.multiResolveScala(false)
      for (result <- resolve) {
        def applyProblem(qualifiedName: String): Unit = {
          val fixes = new ArrayBuffer[LocalQuickFix]()
          if (!ScalaCodeStyleSettings.getInstance(q.getProject).isAddFullQualifiedImports) {
            fixes += new EnableFullQualifiedImports()
          }
          fixes += new MakeFullQualifiedImportFix(q, qualifiedName)
          holder.registerProblem(q, ScalaInspectionBundle.message("relative.import.detected"), fixes.toSeq*)
        }
        result.element match {
          case p: PsiPackage if p.getQualifiedName.contains(".") =>
            applyProblem(p.getQualifiedName)
          case c: ScObject if c.isTopLevel && c.qualifiedName.contains(".") =>
            applyProblem(c.qualifiedName)
          case _ =>
        }
      }
    case _ =>
  }
}

object RelativeImportInspection {
  @tailrec
  def qual(st: ScStableCodeReference): ScStableCodeReference = st.qualifier match {
    case Some(q) => qual(q)
    case _ => st
  }
}

private final class EnableFullQualifiedImports extends LocalQuickFix {
  override def getName: LocalizeValue = LocalizeValue.of(getFamilyName)

  def getFamilyName: String = ScalaInspectionBundle.message("family.name.enable.full.qualified.imports")

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    ScalaCodeStyleSettings.getInstance(project).values.set(ScalaCodeStyle.ADD_FULL_QUALIFIED_IMPORTS, Boolean.box(true))
  }

  override def generatePreview(project: Project, previewDescriptor: ProblemDescriptor): IntentionPreviewInfo =
    IntentionPreviewInfo.EMPTY
}

private class MakeFullQualifiedImportFix(q: ScStableCodeReference, fqn: String)
        extends AbstractFixOnPsiElement(ScalaBundle.message("make.import.fully.qualified"), q) {

  override protected def doApplyFix(ref: ScStableCodeReference)
                                   (implicit project: Project): Unit = {
    val newRef = createReferenceFromText(fqn, ref.getContext, ref)
    val newFqn = RelativeImportInspection.qual(newRef).resolve() match {
      case p: PsiPackage if p.getQualifiedName.contains(".") => "_root_." + fqn
      case _: PsiPackage => fqn
      case _ => "_root_." + fqn
    }
    ref.replace(createReferenceFromText(newFqn))
  }
}
