package org.jetbrains.plugins.scala.lang.formatting.settings

import consulo.application.Application
import consulo.codeEditor.{EditorEx, EditorFactory, EditorSettings}
import consulo.colorScheme.EditorColorsManager
import consulo.fileChooser.{FileChooserDescriptorFactory, FileChooserTextBoxBuilder}
import consulo.language.Language
import consulo.language.codeStyle.CodeStyleSettings
import consulo.language.editor.highlight.LayeredLexerEditorHighlighter
import consulo.language.editor.highlight.SyntaxHighlighterFactory.getSyntaxHighlighter
import consulo.localize.LocalizeValue
import consulo.platform.base.icon.PlatformIconGroup
import consulo.project.Project
import consulo.ui.annotation.RequiredUIAccess
import consulo.ui.ex.RelativePoint
import consulo.ui.ex.TextComponentAccessor
import consulo.ui.ex.action.ActionManager
import consulo.ui.ex.awtUnsafe.TargetAWT
import consulo.ui.ex.keymap.util.KeymapUtil
import consulo.ui.ex.popup.{Balloon, JBPopupFactory}
import consulo.ui.layout.{DockLayout, HorizontalLayout, VerticalLayout}
import consulo.ui.style.ComponentColors
import consulo.ui.util.FormBuilder
import consulo.ui.{Button, CheckBox, Component, Label, LabelStyle, ModalityState, Space, TextBox, NotificationType => MessageType}
import org.jetbrains.annotations.Nls
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.extensions.inWriteAction
import org.jetbrains.plugins.scala.lang.formatting.scalafmt.ScalafmtDynamicConfigService
import org.jetbrains.plugins.scala.lang.formatting.scalafmt.ScalafmtDynamicConfigService.ConfigResolveError
import org.jetbrains.plugins.scala.lang.formatting.scalafmt.ScalafmtDynamicConfigService.ConfigResolveError.{ConfigError, ConfigScalafmtResolveError}
import org.jetbrains.plugins.scala.lang.formatting.scalafmt.utils.ScalafmtConfigUtils
import org.jetbrains.plugins.scala.lang.formatting.settings.EdtRequestTracker.Request
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalafmtSettingsConfigResolver.{Completion, Failure, LoadedConfig, Result, RunningTask, Version}
import org.scalafmt.dynamic.ScalafmtVersion

import java.awt.Point
import java.util.Collections.emptyList
import javax.swing.{JComponent, JPanel}

/**
 * Edits Scalafmt settings and previews the selected configuration.
 *
 * Supplying the resolver separately keeps formatter resolution independent of UI updates.
 * The public single-argument constructor supplies the production resolver.
 *
 * @param settings initial code style settings for this panel
 * @param configResolver loads configurations and resolves formatter versions on a worker thread.
 *                       The panel dispatches UI updates to EDT and ignores stale completions.
 */
final class ScalaFmtSettingsPanel private[settings](
  settings: CodeStyleSettings,
  configResolver: ScalafmtSettingsConfigResolver
) extends ScalaCodeStylePanelBase(settings, "Scalafmt") {

  def this(settings: CodeStyleSettings) = this(settings, ScalafmtSettingsConfigResolver)

  import ScalaFmtSettingsPanel._

  override val getEditor: EditorEx = createConfigEditor

  override def dispose(): Unit = {
    cancelResolution()
    super.dispose()
    if (getEditor != null) {
      EditorFactory.getInstance().releaseEditor(getEditor)
    }
  }

  override def apply(settings: CodeStyleSettings): Unit = {
    val editorText = getEditor.getDocument.getText
    val configTextChangedInEditor = previewState.source.exists(_.originalText != editorText)

    val scalaSettings = settings.getCustomSettings(classOf[ScalaCodeStyleSettings])
    val formatterChanged = isPanelEnabled != scalaSettings.USE_SCALAFMT_FORMATTER

    val modified = isModified(settings) || formatterChanged
    if (!modified) return

    scalaSettings.SCALAFMT_SHOW_INVALID_CODE_WARNINGS = showScalaFmtInvalidCodeWarnings.getValue.booleanValue
    scalaSettings.SCALAFMT_USE_INTELLIJ_FORMATTER_FOR_RANGE_FORMAT = useIntellijFormatterForRangeFormat.getValue.booleanValue
    scalaSettings.SCALAFMT_REFORMAT_ON_FILES_SAVE = reformatOnFileSaveCheckBox.getValue.booleanValue
    scalaSettings.SCALAFMT_FALLBACK_TO_DEFAULT_SETTINGS = fallBackToDefaultSettings.getValue.booleanValue

    val configPathNew = configPathFromUi

    // Apply persists the requested path immediately; missing-file feedback arrives with the background lookup.
    scalaSettings.SCALAFMT_CONFIG_PATH = configPathNew
    if (configTextChangedInEditor && previewState.requestedPath.contains(configPathNew)) {
      previewState.source.foreach { config =>
        inWriteAction(config.document.setText(editorText))
      }
    }

    isPanelEnabled = scalaSettings.USE_SCALAFMT_FORMATTER
    if (!isPanelEnabled) {
      cancelResolution()
      updateConfigurationUi()
    } else if (formatterChanged || configTextChangedInEditor || !previewState.requestedPath.contains(configPathNew)) {
      reloadConfiguration()
    }
    updateUseIntellijWarningVisibility(scalaSettings)
  }

  private def configPathFromUi: String =
    Option(externalFormatterSettingsPath.getComponent.getValue).getOrElse("").trim

  //noinspection HardCodedStringLiteral
  private def updateScalafmtVersionLabel(version: String, isDefault: Boolean = false): Unit = {
    if (scalafmtVersionLabel == null) return
    scalafmtVersionLabel.setText(version + (if (isDefault) s" (${ScalaBundle.message("scalafmt.default")})" else ""))
  }

  @RequiredUIAccess
  private def updateResolution(result: Result): Unit = result match {
    case Right(Version(version, isDefault)) =>
      updateScalafmtVersionLabel(version.toString, isDefault)
    case Left(failure) =>
      handleResolutionFailure(failure)
  }

  @RequiredUIAccess
  private def handleResolutionFailure(failure: Failure): Unit = failure match {
    case Failure(error: ConfigError, Some(Version(version, isDefault))) =>
      updateScalafmtVersionLabel(version.toString, isDefault)
      reportConfigResolveError(error)
    case Failure(error: ConfigError, None) =>
      reportConfigResolveError(error)
    case Failure(ConfigScalafmtResolveError(error), _) =>
      updateScalafmtVersionLabel("")
      reportCantResolveVersion(error.version)
  }

  private def reportConfigResolveError(configResolveError: ConfigResolveError): Unit = {
    import ConfigResolveError._
    configResolveError match {
      case ConfigFileNotFound(configPath) => reportConfigFileNotFound(configPath)
      case ConfigParseError(_, exception) => reportConfigParseError(exception.getMessage)
      case ConfigCyclicDependenciesError(_, _) => reportConfigParseError(ScalaBundle.message("scalafmt.config.load.errors.cyclic.includes.detected"))
      case ConfigScalafmtResolveError(error) => reportCantResolveVersion(error.version)
    }
  }

  private def reportConfigParseError(errorMessage: String): Unit = {
    val component = previewPanel
    displayMessage(
      ScalaBundle.message("scalafmt.settings.panel.errors.failed.to.parse.config", errorMessage),
      component, component.getWidth - 10, component.getHeight - 55, Balloon.Position.above,
      MessageType.WARNING
    )
  }

  private def reportCantResolveVersion(version: ScalafmtVersion): Unit = {
    val component = previewPanel
    displayMessage(
      ScalaBundle.message("scalafmt.settings.panel.errors.cant.resolve.version", version),
      component, component.getWidth - 10, component.getHeight - 55, Balloon.Position.above,
      MessageType.WARNING
    )
  }

  private def reportConfigFileNotFound(configPath: String): Unit = {
    val component = configPathComponent
    displayMessage(
      ScalaBundle.message("scalafmt.settings.panel.errors.cant.find.config.file", configPath),
      component, component.getWidth / 2, component.getHeight, Balloon.Position.below,
      MessageType.ERROR
    )
  }

  private def configPathComponent: JComponent =
    TargetAWT.to(externalFormatterSettingsPath.getComponent).asInstanceOf[JComponent]

  private def displayMessage(@Nls text: String, relativeTo: JComponent,
                             xPosition: Int, yPosition: Int,
                             direction: Balloon.Position,
                             messageType: MessageType): Unit = {
    val factory = JBPopupFactory.getInstance.createHtmlTextBalloonBuilder(text, messageType, null)
    val balloon = factory.createBalloon()
    val balloonPosition = new RelativePoint(relativeTo, new Point(xPosition, yPosition))
    balloon.show(balloonPosition, direction)
  }

  @RequiredUIAccess
  private def cancelResolution(): Unit = {
    resolutionSession.cancel()
    previewState match {
      case PreviewState.Loading(_) => previewState = PreviewState.Unloaded
      case _ =>
    }
  }

  @RequiredUIAccess
  private def reloadConfiguration(createConfig: Boolean = false): Unit = {
    cancelResolution()

    val path = configPathFromUi
    val initialPreview = if (projectOpt.isDefined) PreviewState.Loading(path) else PreviewState.Unloaded
    updatePreview(initialPreview)
    updateScalafmtVersionLabel("")

    val modalityState = Application.get().getCurrentModalityState
    projectOpt.foreach(startConfigurationResolution(path, createConfig, modalityState))
  }

  @RequiredUIAccess
  private def startConfigurationResolution(
    path: String,
    createConfig: Boolean,
    modalityState: ModalityState
  )(project: Project): Unit =
    resolutionSession.start(startConfigurationTask(project, path, createConfig, modalityState))

  @RequiredUIAccess
  private def startConfigurationTask(
    project: Project,
    path: String,
    createConfig: Boolean,
    modalityState: ModalityState
  )(request: Request): RunningTask =
    configResolver.resolveConfigAsync(
      project,
      path,
      onLoaded = onConfigurationLoaded(project, path, modalityState, request),
      onFinished = onConfigurationFinished(project, modalityState, request),
      createConfig
    )

  private def onConfigurationLoaded(
    project: Project,
    path: String,
    modalityState: ModalityState,
    request: Request
  )(config: Option[LoadedConfig]): Unit =
    request.invokeLaterIfCurrent(modalityState, project) {
      val state = config.fold[PreviewState](PreviewState.Missing(path))(PreviewState.Loaded(path, _))
      updatePreview(state)
    }

  private def onConfigurationFinished(
    project: Project,
    modalityState: ModalityState,
    request: Request
  )(completion: Completion): Unit =
    request.invokeLaterIfCurrent(modalityState, project) {
      resolutionSession.finish(request)
      completeResolution(completion)
    }

  @RequiredUIAccess
  private def completeResolution(completion: Completion): Unit = completion match {
    case Completion.Resolved(result) =>
      updateResolution(result)
    case Completion.Cancelled =>
      previewState match {
        case PreviewState.Loading(path) =>
          updatePreview(PreviewState.Cancelled(path))
        case _ =>
          // Retain a loaded preview, including edits made while resolving the formatter.
      }
    case Completion.Failed(_) =>
      previewState match {
        case PreviewState.Loading(path) =>
          updatePreview(PreviewState.Failed(path))
        case _ =>
          displayMessage(
            ScalaBundle.message("scalafmt.settings.panel.configuration.failed"),
            configPathComponent, 0, configPathComponent.getHeight,
            Balloon.Position.below, MessageType.WARNING
          )
      }
  }

  @RequiredUIAccess
  private def updatePreview(state: PreviewState): Unit = {
    previewState = state
    setPreviewText(state.source.fold("")(_.originalText))
    updateConfigurationUi()
  }

  @RequiredUIAccess
  private def setPreviewText(text: String): Unit =
    inWriteAction(getEditor.getDocument.setText(text))

  override def isModified(settings: CodeStyleSettings): Boolean = {
    val scalaSettings = settings.getCustomSettings(classOf[ScalaCodeStyleSettings])
    scalaSettings.SCALAFMT_CONFIG_PATH.trim != configPathFromUi ||
      scalaSettings.SCALAFMT_SHOW_INVALID_CODE_WARNINGS != showScalaFmtInvalidCodeWarnings.getValue.booleanValue ||
      scalaSettings.SCALAFMT_USE_INTELLIJ_FORMATTER_FOR_RANGE_FORMAT != useIntellijFormatterForRangeFormat.getValue.booleanValue ||
      scalaSettings.SCALAFMT_REFORMAT_ON_FILES_SAVE != reformatOnFileSaveCheckBox.getValue.booleanValue ||
      scalaSettings.SCALAFMT_FALLBACK_TO_DEFAULT_SETTINGS != fallBackToDefaultSettings.getValue.booleanValue ||
      previewState.source.exists(_.originalText != getEditor.getDocument.getText)
  }

  override def resetImpl(codeStyleSettings: CodeStyleSettings): Unit = {
    val scalaSettings = codeStyleSettings.getCustomSettings(classOf[ScalaCodeStyleSettings])
    val configPath = scalaSettings.SCALAFMT_CONFIG_PATH.trim

    externalFormatterSettingsPath.getComponent.setValue(configPath, false)
    showScalaFmtInvalidCodeWarnings.setValue(scalaSettings.SCALAFMT_SHOW_INVALID_CODE_WARNINGS)
    useIntellijFormatterForRangeFormat.setValue(scalaSettings.SCALAFMT_USE_INTELLIJ_FORMATTER_FOR_RANGE_FORMAT)
    reformatOnFileSaveCheckBox.setValue(scalaSettings.SCALAFMT_REFORMAT_ON_FILES_SAVE)
    fallBackToDefaultSettings.setValue(scalaSettings.SCALAFMT_FALLBACK_TO_DEFAULT_SETTINGS)

    isPanelEnabled = scalaSettings.USE_SCALAFMT_FORMATTER
    if (isPanelEnabled) {
      reloadConfiguration()
    } else {
      cancelResolution()
      updateConfigurationUi()
    }

    updateUseIntellijWarningVisibility(scalaSettings)
  }

  override protected def getPanelInner: Component = {
    if (myPanel == null) {
      myPanel = buildInnerPanel
    }
    myPanel
  }

  @RequiredUIAccess
  private def buildInnerPanel: Component = {
    showScalaFmtInvalidCodeWarnings = CheckBox.create(LocalizeValue.of(ScalaBundle.message("scalafmt.settings.panel.show.warnings.when.formatting.invalid.code")))
    useIntellijFormatterForRangeFormat = CheckBox.create(LocalizeValue.of(ScalaBundle.message("scalafmt.settings.panel.use.intellij.formatter.for.code.range.formatting")))
    useIntellijWarning = Label.create()
    useIntellijWarning.setImage(PlatformIconGroup.generalWarning())
    useIntellijWarning.setToolTipText(LocalizeValue.of(ScalaBundle.message("scalafmt.settings.panel.use.intellij.formatter.for.code.range.formatting.warning.tooltip")))
    useIntellijFormatterForRangeFormat.addValueListener { _ =>
      useIntellijWarning.setVisible(!useIntellijFormatterForRangeFormat.getValue)
    }
    val useIntellijFormatterWrapper = HorizontalLayout.create(Space.X_SMALL)
      .add(useIntellijFormatterForRangeFormat)
      .add(useIntellijWarning)

    def saveActionsShortcutsText: String = {
      val actionManager = ActionManager.getInstance

      val saveAllShortcut = Option(actionManager.getKeyboardShortcut("SaveAll"))
      val saveDocumentShortcut = Option(actionManager.getKeyboardShortcut("SaveDocument"))

      val shortcuts = saveAllShortcut.toSeq ++ saveDocumentShortcut
      val shortcutTexts = shortcuts.map(KeymapUtil.getShortcutText)
      shortcutTexts.mkString(", ")
    }

    reformatOnFileSaveCheckBox = CheckBox.create(LocalizeValue.of(ScalaBundle.message("scalafmt.settings.panel.reformat.on.file.save", saveActionsShortcutsText)))
    // upstream: ComponentPanelBuilder.createCommentComponent
    reformatOnFileSaveComment = Label.create(LocalizeValue.of(ScalaBundle.message("scalafmt.settings.panel.reformat.on.file.save.tooltip", KeymapUtil.getFirstKeyboardShortcutText("ReformatCode"))))
    reformatOnFileSaveComment.addStyle(LabelStyle.FONT_SMALL)
    reformatOnFileSaveComment.setForegroundColor(ComponentColors.DISABLED_TEXT)
    fallBackToDefaultSettings = CheckBox.create(LocalizeValue.of(ScalaBundle.message("scalafmt.settings.panel.fallback.to.default.settings")))

    externalFormatterSettingsPath = createConfigPathField()

    scalafmtVersionLabel = Label.create()

    configStatusLabel = Label.create()
    configStatusButton = Button.create(LocalizeValue.of(ScalaBundle.message("scalafmt.can.not.find.config.file.create.new")), _ =>
      reloadConfiguration(createConfig = previewState.isInstanceOf[PreviewState.Missing])
    )
    configStatusGroup = HorizontalLayout.create(Space.MEDIUM).add(configStatusLabel).add(configStatusButton)

    // the config editor preview is the platform Swing panel
    previewPanel = new JPanel()
    installPreviewPanel(previewPanel)
    getEditor.getComponent.setPreferredSize(TargetAWT.to(configStatusGroup).getPreferredSize)

    val form = FormBuilder.create()
      .addLabeled(LocalizeValue.of(ScalaBundle.message("scalafmt.settings.panel.configuration.label") + ":"), externalFormatterSettingsPath.getComponent)
      .addLabeled(LocalizeValue.of(ScalaBundle.message("scalafmt.settings.panel.scalafmt.version.label") + ":"), scalafmtVersionLabel)
      .build()

    val options = VerticalLayout.create()
      .add(showScalaFmtInvalidCodeWarnings)
      .add(useIntellijFormatterWrapper)
      .add(HorizontalLayout.create().add(reformatOnFileSaveCheckBox).add(reformatOnFileSaveComment))
      .add(fallBackToDefaultSettings)
      .add(form)
      .add(configStatusGroup)

    val inner = DockLayout.create(Space.MEDIUM)
      .top(options)
      .center(TargetAWT.wrap(previewPanel))
    inner.paddingBuilder().verticalSet(Space.MEDIUM).horizontalSet(Space.LARGE).apply()

    updateConfigurationUi()

    inner
  }

  @RequiredUIAccess
  private def createConfigPathField(): FileChooserTextBoxBuilder.Controller = {
    // if config path text field is empty we want to select default config file in project tree of file browser
    val textAccessor = new TextComponentAccessor[TextBox]() {
      override def setValue(textField: TextBox, text: String, fireListeners: Boolean): Unit = {
        textField.setValue(text, fireListeners)
        onConfigPathCommitted()
      }

      override def getValue(textField: TextBox): String = {
        val path = ScalafmtConfigUtils.actualConfigPath(Option(textField.getValue).getOrElse(""))
        val absolutePath = projectOpt.flatMap(ScalafmtConfigUtils.projectConfigFileAbsolutePath(_, path))
        absolutePath.getOrElse(DefaultConfigFilePath)
      }
    }

    val controller = FileChooserTextBoxBuilder.create(null)
      .dialogTitle(LocalizeValue.of(customSettingsTitle))
      .dialogDescription(LocalizeValue.of(customSettingsTitle))
      .fileChooserDescriptor(FileChooserDescriptorFactory.createSingleFileNoJarsDescriptor().withExtensionFilter("conf"))
      .textBoxAccessor(textAccessor)
      .build()

    val textBox = controller.getComponent
    //noinspection HardCodedStringLiteral
    textBox.setPlaceholder(LocalizeValue.of(ScalaBundle.message("scalafmt.default.path", DefaultConfigFilePath)))
    textBox.addBlurListener(_ => onConfigPathCommitted())

    controller
  }

  @RequiredUIAccess
  private def onConfigPathCommitted(): Unit = {
    val path = configPathFromUi
    // only whitespaces show the placeholder
    if (path.isEmpty) externalFormatterSettingsPath.getComponent.setValue(null, false)
    // Compare requested paths without probing the file system, including while a lookup is still pending.
    // Reset and Create reload explicitly; ordinary focus changes preserve unapplied preview edits.
    if (isPanelEnabled && !previewState.requestedPath.contains(path)) reloadConfiguration()
  }

  @RequiredUIAccess
  def onProjectSet(aProject: Project): Unit = {
    projectOpt = Some(aProject)
    resetImpl(settings)
  }

  private def updateUseIntellijWarningVisibility(settings: ScalaCodeStyleSettings): Unit = {
    if (useIntellijWarning == null) return
    useIntellijWarning.setVisible(!settings.SCALAFMT_USE_INTELLIJ_FORMATTER_FOR_RANGE_FORMAT)
  }

  @RequiredUIAccess
  private def updateConfigurationUi(): Unit = {
    val statusText = previewState match {
      case PreviewState.Missing(_) => Some(ScalaBundle.message("scalafmt.settings.panel.no.config.found.under.path.using.default"))
      case PreviewState.Cancelled(_) => Some(ScalaBundle.message("scalafmt.settings.panel.configuration.cancelled"))
      case PreviewState.Failed(_) => Some(ScalaBundle.message("scalafmt.settings.panel.configuration.failed"))
      case _ => None
    }
    configStatusLabel.setText(statusText.fold(LocalizeValue.empty())(LocalizeValue.of))
    val actionText = previewState match {
      case PreviewState.Cancelled(_) | PreviewState.Failed(_) => ScalaBundle.message("scalafmt.settings.panel.retry")
      case _ => ScalaBundle.message("scalafmt.can.not.find.config.file.create.new")
    }
    configStatusButton.setText(LocalizeValue.of(actionText))
    previewPanel.setVisible(isPanelEnabled && previewState.source.isDefined)
    configStatusGroup.setVisible(isPanelEnabled && statusText.isDefined)
  }

  private var projectOpt: Option[Project] = None
  private var isPanelEnabled: Boolean = false

  private var previewState: PreviewState = PreviewState.Unloaded

  /**
   * Owns asynchronous configuration work and guards preview, version and error updates for this panel.
   *
   * For example, configuration A starts downloading formatter `2.7.5`.
   * The user then selects configuration B with cached formatter `3.11.5`,
   * whose result updates the version label first. When A finishes later, applying
   * its result would incorrectly display `2.7.5` while B is selected.
   * The session's request guard skips A's stale UI update even if cooperative cancellation has not stopped its worker.
   *
   * Each lookup starts a new request guarding both preview and resolution updates.
   * Replacement, reset while disabled, and disposal invalidate outstanding completions
   * and cancel the previous worker. Checking on EDT after dispatch also prevents
   * already queued results from updating a newer selection.
   */
  private val resolutionSession = new ConfigurationResolutionSession

  private var scalafmtVersionLabel: Label = scala.compiletime.uninitialized
  private var configStatusGroup: Component = scala.compiletime.uninitialized
  private var configStatusLabel: Label = scala.compiletime.uninitialized
  private var configStatusButton: Button = scala.compiletime.uninitialized
  private var previewPanel: JPanel = scala.compiletime.uninitialized
  private var myPanel: Component = scala.compiletime.uninitialized
  private var externalFormatterSettingsPath: FileChooserTextBoxBuilder.Controller = scala.compiletime.uninitialized
  private var showScalaFmtInvalidCodeWarnings: CheckBox = scala.compiletime.uninitialized
  private var useIntellijFormatterForRangeFormat: CheckBox = scala.compiletime.uninitialized
  private var useIntellijWarning: Label = scala.compiletime.uninitialized
  private var reformatOnFileSaveCheckBox: CheckBox = scala.compiletime.uninitialized
  private var reformatOnFileSaveComment: Label = scala.compiletime.uninitialized
  private var fallBackToDefaultSettings: CheckBox = scala.compiletime.uninitialized

  private val customSettingsTitle = ScalaBundle.message("scalafmt.settings.panel.select.custom.scalafmt.configuration.file")
  //noinspection HardCodedStringLiteral
  private val DefaultConfigFilePath = s".${java.io.File.separatorChar}${ScalafmtDynamicConfigService.DefaultConfigurationFileName}"
}

object ScalaFmtSettingsPanel {

  /**
   * Availability of the configuration preview, independent of formatter download progress.
   * A loaded preview keeps its requested path and source together so Apply cannot mix files.
   */
  private sealed abstract class PreviewState(val requestedPath: Option[String]) {
    def source: Option[LoadedConfig] = None
  }

  private object PreviewState {
    /**
     * No preview or requested path is retained, either initially or after invalidating
     * a lookup that had not loaded a configuration yet.
     */
    case object Unloaded extends PreviewState(None)

    /**
     * A lookup is pending for this path, so configuration availability is still unknown.
     * Both the preview and the Create action remain hidden until loading completes.
     */
    final case class Loading(path: String) extends PreviewState(Some(path))

    /**
     * No configuration was loaded for this path, so the panel offers to create one.
     * Formatter resolution can still continue using the default version.
     */
    final case class Missing(path: String) extends PreviewState(Some(path))

    /**
     * Loading was cancelled before a preview arrived; the panel offers Retry.
     * Cancellation after preview delivery retains the loaded configuration instead.
     */
    final case class Cancelled(path: String) extends PreviewState(Some(path))

    /**
     * An unexpected failure prevented preview delivery; the panel offers Retry.
     * Failures after loading retain the preview, including any unapplied edits.
     */
    final case class Failed(path: String) extends PreviewState(Some(path))

    /**
     * The source document and its initial text are available for an editable preview,
     * independently of whether formatter resolution or configuration validation succeeds.
     * Keeping the requested path with the source lets Apply target the correct document.
     */
    final case class Loaded(path: String, config: LoadedConfig) extends PreviewState(Some(path)) {
      override def source: Option[LoadedConfig] = Some(config)
    }
  }

  object SearchFilter {
    // TODO: will not work in non-english localization, also see ScalaCompileServerForm
    def ScalafmtConfiguration = "Scalafmt Configuration"
  }

  //copied from CodeStyleAbstractPanel
  //using non-null getPreviewText breaks setting saving (!!!)
  private def createConfigEditor: EditorEx = {
    val editorFactory = EditorFactory.getInstance
    val editorDocument = editorFactory.createDocument("")
    val editor = editorFactory.createEditor(editorDocument)
      .asInstanceOf[EditorEx]

    val hoconLanguage = Language.findLanguageByID("HOCON")
    fillEditorSettings(editor.getSettings, hoconLanguage)

    if (hoconLanguage != null) {
      val highlighter = new LayeredLexerEditorHighlighter(
        getSyntaxHighlighter(hoconLanguage, null, null),
        EditorColorsManager.getInstance.getGlobalScheme // upstream: new DefaultColorsScheme
      )
      editor.setHighlighter(highlighter)
    }

    editor
  }

  private def fillEditorSettings(settings: EditorSettings,
                                       language: Language): Unit = {
    // upstream: settings.setLanguageSupplier(() => language)
    settings.setWhitespacesShown(true)
    settings.setLineMarkerAreaShown(false)
    settings.setIndentGuidesShown(false)
    settings.setLineNumbersShown(false)
    settings.setFoldingOutlineShown(false)
    settings.setAdditionalColumnsCount(0)
    settings.setAdditionalLinesCount(1)
    settings.setUseSoftWraps(false)
    settings.setSoftMargins(emptyList[Integer])
  }
}
