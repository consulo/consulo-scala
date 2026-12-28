package org.jetbrains.plugins.scala.codeInsight.hints

import consulo.application.progress.DumbProgressIndicator
import consulo.codeEditor.Editor
import consulo.disposer.Disposable
import consulo.language.editor.inlay.InlayGroup
import consulo.language.editor.inlay.setting.{InlayProviderSettingsModel, InlaySettingsOption}
import consulo.language.psi.PsiFile
import consulo.localize.LocalizeValue
import consulo.project.Project
import consulo.ui.Component
import consulo.ui.annotation.RequiredUIAccess
import org.jetbrains.plugins.scala.api.ScalaLanguage
import org.jetbrains.plugins.scala.codeInsight.ScalaCodeInsightSettings
import org.jetbrains.plugins.scala.codeInsight.implicits.{ImplicitHints, ImplicitHintsPass}
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.extensions.StringExt
import org.jetbrains.plugins.scala.lang.psi.api.ScalaFile

import java.util

class ScalaTypeHintsSettingsModel(project: Project)
  extends InlayProviderSettingsModel("Scala.ScalaTypeHintsSettingsModel", ScalaLanguage.INSTANCE) {

  private val insightSettings = ScalaCodeInsightSettings.getInstance()

  //noinspection ScalaExtractStringToBundle
  override def getName: LocalizeValue = LocalizeValue.of("Type Hints")

  override def getGroup: InlayGroup = InlayGroup.TYPES_GROUP

  override def getDescription: LocalizeValue =
    LocalizeValue.of(ScalaCodeInsightBundle.message("type.hints.description", ScalaHintsSettings.xRayModeTipText))

  private val memberVariables = option("member.variables", "showMemberVariableType",
    () => insightSettings.showPropertyType, insightSettings.showPropertyType = _)

  private val localVariables = option("local.variables", "showLocalVariableType",
    () => insightSettings.showLocalVariableType, insightSettings.showLocalVariableType = _)

  private val methodResults = option("method.results", "showMethodResultType",
    () => insightSettings.showFunctionReturnType, insightSettings.showFunctionReturnType = _)

  private val options = util.List.of(memberVariables, localVariables, methodResults)

  private def option(key: String, id: String, load: () => Boolean, store: Boolean => Unit): InlaySettingsOption =
    new InlaySettingsOption(
      "Scala.ScalaTypeHintsSettingsModel." + id,
      LocalizeValue.of(ScalaCodeInsightBundle.message(key)),
      LocalizeValue.of(ScalaCodeInsightBundle.message(key + ".description", ScalaHintsSettings.xRayModeTipText)),
      () => load(),
      (value: java.lang.Boolean) => store(value)
    )

  override def getOptions: util.List[InlaySettingsOption] = options

  private val generalSettings = new GeneralSettingsPanel(
    () => insightSettings.showObviousType, insightSettings.showObviousType = _,
    () => insightSettings.preserveIndents, insightSettings.preserveIndents = _,
    () => insightSettings.presentationLength, insightSettings.presentationLength = _,
    () => fireChanged()
  )

  @RequiredUIAccess
  override def createComponent(uiDisposable: Disposable): Component = generalSettings.createComponent()

  override def getPreviewText(option: InlaySettingsOption): String = {
    if (project.isDefault)
      return null

    """
      |class Person {
      |  val birthYear = 5 + 5
      |
      |  def ageInYear(year: Int) = {
      |    val diff = year - birthYear
      |    math.max(0, diff)
      |  }
      |}
      |""".stripMargin.withNormalizedSeparator.trim
  }

  override def collectPreview(editor: Editor, psiFile: PsiFile, option: InlaySettingsOption): Runnable = {
    val settings = new ScalaHintsSettings.Defaults {
      override def showMethodResultType: Boolean = isShown(methodResults)
      override def showMemberVariableType: Boolean = isShown(memberVariables)
      override def showLocalVariableType: Boolean = isShown(localVariables)
      override def showObviousType: Boolean = generalSettings.showObviousTypes
      override def preserveIndents: Boolean = generalSettings.getPreserveIntends
      override def presentationLength: Int = generalSettings.getPresentationLength
    }
    val previewPass = new ImplicitHintsPass(editor, psiFile.asInstanceOf[ScalaFile], settings, isPreviewPass = true)
    previewPass.doCollectInformation(DumbProgressIndicator.INSTANCE)
    () => previewPass.doApplyInformationToEditor()
  }

  private def isShown(option: InlaySettingsOption): Boolean = isEnabled && option.getValue

  // the hints as a whole have no setting of their own, they are off when all the kinds are
  private def isAnyStored: Boolean =
    insightSettings.showPropertyType || insightSettings.showLocalVariableType || insightSettings.showFunctionReturnType

  override protected def loadEnabled(): Boolean = isAnyStored

  override protected def storeEnabled(enabled: Boolean): Unit =
    if (!enabled) {
      insightSettings.showPropertyType = false
      insightSettings.showLocalVariableType = false
      insightSettings.showFunctionReturnType = false
    }

  override def isModified: Boolean = {
    val isAnyShown = isShown(memberVariables) || isShown(localVariables) || isShown(methodResults)
    isAnyShown != isAnyStored ||
      isAnyShown && options.stream().anyMatch(_.isModified) ||
      generalSettings.isModified
  }

  override def apply(): Unit = {
    super.apply()
    generalSettings.saveSettings()
    ImplicitHints.updateInAllEditors()
  }

  override def reset(): Unit = {
    super.reset()
    generalSettings.reset()
  }
}

object ScalaTypeHintsSettingsModel {
  def navigateTo(project: Project): Unit = navigateToInlaySettings(project)
}
