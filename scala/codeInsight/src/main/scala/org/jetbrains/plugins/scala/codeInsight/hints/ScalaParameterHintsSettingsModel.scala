package org.jetbrains.plugins.scala.codeInsight.hints

import consulo.language.editor.inlay.InlayGroup
import consulo.language.editor.inlay.setting.{InlayExcludeList, InlayProviderSettingsModel}
import consulo.localize.LocalizeValue
import consulo.project.Project
import org.jetbrains.plugins.scala.api.ScalaLanguage
import org.jetbrains.plugins.scala.codeInsight.implicits.ImplicitHints
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.codeInsight.ScalaCodeInsightSettings

class ScalaParameterHintsSettingsModel
  extends InlayProviderSettingsModel("Scala.ParameterHintsSettingsModel", ScalaLanguage.INSTANCE) {

  // upstream: the settings key is getLanguageForSettingKey(language) - the Scala provider is not registered, so it is the language
  private val excludeList = new InlayExcludeList(ScalaLanguage.INSTANCE, ScalaInlayParameterHintsProvider)

  override def getGroup: InlayGroup = InlayGroup.PARAMETERS_GROUP

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("parameter.name.hints"))

  override def getDescription: LocalizeValue =
    LocalizeValue.of(ScalaCodeInsightBundle.message("parameter.name.hints.description", ScalaHintsSettings.xRayModeTipText))

  override def getExcludeList: InlayExcludeList = excludeList

  override protected def loadEnabled(): Boolean = ScalaCodeInsightSettings.getInstance().showParameterNames

  override protected def storeEnabled(enabled: Boolean): Unit = ScalaCodeInsightSettings.getInstance().showParameterNames = enabled

  override def apply(): Unit = {
    super.apply()
    ImplicitHints.updateInAllEditors()
  }
}

object ScalaParameterHintsSettingsModel {
  def navigateTo(project: Project): Unit = navigateToInlaySettings(project)
}
