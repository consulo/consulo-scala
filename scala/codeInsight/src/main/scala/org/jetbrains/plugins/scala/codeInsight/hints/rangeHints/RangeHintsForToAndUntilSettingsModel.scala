package org.jetbrains.plugins.scala.codeInsight.hints.rangeHints

import consulo.codeEditor.Editor
import consulo.language.editor.inlay.InlayGroup
import consulo.language.editor.inlay.setting.{InlayProviderSettingsModel, InlaySettingsOption}
import consulo.language.psi.PsiFile
import consulo.localize.LocalizeValue
import consulo.project.Project
import org.jetbrains.plugins.scala.api.ScalaLanguage
import org.jetbrains.plugins.scala.codeInsight.ScalaCodeInsightSettings
import org.jetbrains.plugins.scala.codeInsight.hints.{ScalaHintsSettings, navigateToInlaySettings}
import org.jetbrains.plugins.scala.codeInsight.implicits.ImplicitHints
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.extensions.StringExt

class RangeHintsForToAndUntilSettingsModel(project: Project)
  extends InlayProviderSettingsModel("Scala.RangeHintsForToAndUntilSettingsModel", ScalaLanguage.INSTANCE) {

  override protected def loadEnabled(): Boolean = ScalaCodeInsightSettings.getInstance().showRangeHintsForToAndUntil

  override protected def storeEnabled(enabled: Boolean): Unit = ScalaCodeInsightSettings.getInstance().showRangeHintsForToAndUntil = enabled

  override def getGroup: InlayGroup = InlayGroup.VALUES_GROUP

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("range.hints.for.to.and.until"))

  override def getDescription: LocalizeValue =
    LocalizeValue.of(ScalaCodeInsightBundle.message("range.hints.for.to.and.until.description", ScalaHintsSettings.xRayModeTipText))

  override def getPreviewText(option: InlaySettingsOption): String = {
    if (project.isDefault)
      return null

    """
      |val r1 = 1 to 10
      |val r2 = 1.to(10)
      |val r3 = 1 until 10
      |val r4 = 1 until (10, -1)
      |""".stripMargin.withNormalizedSeparator.trim
  }

  // a pass keeps what it has collected, and a preview can be collected again before the last one is shown
  private def createPreviewPass(): RangeInlayHintsPass = new RangeInlayHintsPass {
    override def isPreview: Boolean = true
    override val settings: ScalaHintsSettings = new ScalaHintsSettings.Defaults {
      override def showRangeHintsForToAndUntil: Boolean = isEnabled
    }
  }

  override def collectPreview(editor: Editor, psiFile: PsiFile, option: InlaySettingsOption): Runnable = {
    val previewPass = createPreviewPass()
    previewPass.collectRangeHints(editor, psiFile)
    () => previewPass.regenerateRangeInlayHints(editor, editor.getInlayModel, psiFile)
  }

  override def apply(): Unit = {
    super.apply()
    ImplicitHints.updateInAllEditors()
  }
}

object RangeHintsForToAndUntilSettingsModel {
  def navigateTo(project: Project): Unit = navigateToInlaySettings(project)
}
