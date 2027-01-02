package org.jetbrains.plugins.scala.annotator.quickfix

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.localize.LocalizeValue
import consulo.language.editor.inspection.FileModifier
import consulo.project.Project
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiElement, PsiFile}
import org.jetbrains.plugins.scala.codeInspection.ScalaInspectionBundle
import org.jetbrains.plugins.scala.lang.psi.ScImportsHolder

final class ImportNamedTypeArgumentsFeatureFlagQuickFix(element: PsiElement)
  extends LocalQuickFix {

  override def getName: LocalizeValue = LocalizeValue.of(ImportNamedTypeArgumentsFeatureFlagQuickFix.Text)

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    val importsHolder = element.getContainingFile match {
      case holder: ScImportsHolder => holder
      case _                       => ScImportsHolder.forNewImportInsertion(element)
    }

    importsHolder.addImportForPath(ImportNamedTypeArgumentsFeatureFlagQuickFix.FeatureImportPath, element)
  }

  override def startInWriteAction(): Boolean = true

  override def isAvailable(descriptor: ProblemDescriptor): Boolean =
    element != null && element.isValid

  override def getFileModifierForPreview(target: PsiFile): FileModifier =
    new ImportNamedTypeArgumentsFeatureFlagQuickFix(PsiTreeUtil.findSameElementInCopy(element, target))
}

private object ImportNamedTypeArgumentsFeatureFlagQuickFix {
  private val FeatureName = ScalaInspectionBundle.message("language.feature.named.type.argument")
  private[quickfix] val FeatureImportPath = "scala.language.experimental.namedTypeArguments"

  private[quickfix] val Text = ScalaInspectionBundle.message("import.feature.flag.for.language.feature", FeatureName)
}
