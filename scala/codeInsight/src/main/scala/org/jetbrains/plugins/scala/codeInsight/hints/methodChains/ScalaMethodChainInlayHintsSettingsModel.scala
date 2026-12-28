package org.jetbrains.plugins.scala.codeInsight.hints.methodChains

import consulo.codeEditor.Editor
import consulo.disposer.Disposable
import consulo.language.editor.inlay.InlayGroup
import consulo.language.editor.inlay.setting.{InlayProviderSettingsModel, InlaySettingsOption}
import consulo.language.psi.PsiFile
import consulo.localize.LocalizeValue
import consulo.project.Project
import consulo.ui.{Component, Hyperlink}
import consulo.ui.annotation.RequiredUIAccess
import org.jetbrains.plugins.scala.api.ScalaLanguage
import org.jetbrains.plugins.scala.codeInsight.ScalaCodeInsightSettings
import org.jetbrains.plugins.scala.codeInsight.hints.{ScalaHintsSettings, ScalaTypeHintsSettingsModel, navigateToInlaySettings}
import org.jetbrains.plugins.scala.codeInsight.implicits.ImplicitHints
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.extensions.StringExt

class ScalaMethodChainInlayHintsSettingsModel(project: Project)
  extends InlayProviderSettingsModel("Scala.ScalaMethodChainInlayHintsSettingsModel", ScalaLanguage.INSTANCE) {

  // have a temporary version of the settings, so apply/cancel mechanism works
  private object settings {
    private val global = ScalaCodeInsightSettings.getInstance()
    var alignMethodChainInlayHints: Boolean = global.alignMethodChainInlayHints
    var uniqueTypesToShowMethodChains: Int = global.uniqueTypesToShowMethodChains

    def reset(): Unit = {
      alignMethodChainInlayHints = global.alignMethodChainInlayHints
      uniqueTypesToShowMethodChains = global.uniqueTypesToShowMethodChains
    }

    def apply(): Unit = {
      global.alignMethodChainInlayHints = alignMethodChainInlayHints
      global.uniqueTypesToShowMethodChains = uniqueTypesToShowMethodChains
    }

    def isModified: Boolean =
      global.alignMethodChainInlayHints != alignMethodChainInlayHints ||
        global.uniqueTypesToShowMethodChains != uniqueTypesToShowMethodChains
  }

  override protected def loadEnabled(): Boolean = ScalaCodeInsightSettings.getInstance().showMethodChainInlayHints

  override protected def storeEnabled(enabled: Boolean): Unit =
    ScalaCodeInsightSettings.getInstance().showMethodChainInlayHints = enabled

  override def getGroup: InlayGroup = InlayGroup.METHOD_CHAINS_GROUP

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("method.chain.hints"))

  override def getDescription: LocalizeValue =
    LocalizeValue.of(ScalaCodeInsightBundle.message("method.chain.hints.description", ScalaHintsSettings.xRayModeTipText))

  @RequiredUIAccess
  override def createComponent(uiDisposable: Disposable): Component = {
    val link = Hyperlink.create(LocalizeValue.of(ScalaCodeInsightBundle.message("method.chain.hints.link.to.general.settings")),
      _ => ScalaTypeHintsSettingsModel.navigateTo(project))

    new ScalaMethodChainInlaySettingsPanel(
      () => settings.alignMethodChainInlayHints,
      b => {
        settings.alignMethodChainInlayHints = b
        fireChanged()
      },
      () => settings.uniqueTypesToShowMethodChains,
      i => {
        settings.uniqueTypesToShowMethodChains = i
        fireChanged()
      }
    ).createComponent(link)
  }

  override def getPreviewText(option: InlaySettingsOption): String = {
    if (project.isDefault)
      return null

    """
      |readSettings()
      |  .server
      |  .connect()
      |  .withHandshakeUpgrade
      |  .ping()
      |
      |def readSettings(): Configuration = ???
      |
      |class Configuration(val server: IPAddress)
      |trait IPAddress { def connect(): Connection }
      |trait Connection {
      |  def withHandshakeUpgrade: Connection
      |  def ping(): Int
      |}
      |""".stripMargin.withNormalizedSeparator.trim
  }

  // a pass keeps what it has collected, and a preview can be collected again before the last one is shown
  private def createPreviewPass(): ScalaMethodChainInlayHintsPass = new ScalaMethodChainInlayHintsPass {
    private def modelSettings = ScalaMethodChainInlayHintsSettingsModel.this.settings

    override val settings: ScalaHintsSettings = new ScalaHintsSettings.Defaults {
      override def showMethodChainInlayHints: Boolean = isEnabled
      override def alignMethodChainInlayHints: Boolean = modelSettings.alignMethodChainInlayHints
      override def uniqueTypesToShowMethodChains: Int = modelSettings.uniqueTypesToShowMethodChains
      override def showObviousType: Boolean = true // always show obvious types in the preview
    }
  }

  override def collectPreview(editor: Editor, psiFile: PsiFile, option: InlaySettingsOption): Runnable = {
    val previewPass = createPreviewPass()
    previewPass.collectMethodChainHints(editor, psiFile)
    () => previewPass.regenerateMethodChainHints(editor, editor.getInlayModel, psiFile)
  }

  override def isModified: Boolean = super.isModified || settings.isModified

  override def apply(): Unit = {
    super.apply()
    settings.apply()
    ImplicitHints.updateInAllEditors()
  }

  override def reset(): Unit = {
    super.reset()
    settings.reset()
  }
}

object ScalaMethodChainInlayHintsSettingsModel {
  def navigateTo(project: Project): Unit = navigateToInlaySettings(project)
}
