/*
 * Copyright 2013-2026 consulo.io
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.jetbrains.plugins.scala.lang.formatting.settings

import consulo.application.Application
import consulo.dataContext.DataManager
import consulo.fileChooser.{FileChooserDescriptorFactory, FileChooserTextBoxBuilder}
import consulo.language.codeStyle.property.CodeStyleField
import consulo.language.editor.ui.EditorBoxBuilderFactory
import consulo.localize.LocalizeValue
import consulo.project.Project
import consulo.scala.localize.ScalaCodeStyleLocalize
import consulo.ui.annotation.RequiredUIAccess
import consulo.ui.layout.{DockLayout, HorizontalLayout, VerticalLayout}
import consulo.ui.util.FormBuilder
import consulo.ui.{Button, Component, Label, Space}
import org.jetbrains.plugins.scala.lang.formatting.scalafmt.ScalafmtDynamicConfigService
import org.jetbrains.plugins.scala.lang.formatting.scalafmt.ScalafmtDynamicConfigService.ConfigResolveError
import org.jetbrains.plugins.scala.lang.formatting.scalafmt.ScalafmtDynamicConfigService.ConfigResolveError._
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalafmtSettingsConfigResolver.{Completion, Failure, LoadedConfig, Version}

import java.util.function.Consumer

/**
 * The path of the Scalafmt configuration. The configuration is only read, and the formatter for it only downloaded, when the user asks
 * to check it.
 */
private[settings] final class ScalafmtConfigField @RequiredUIAccess()(onChange: Consumer[String]) extends CodeStyleField[String] {
  private val pathController: FileChooserTextBoxBuilder.Controller = FileChooserTextBoxBuilder.create(null)
    .dialogTitle(ScalaCodeStyleLocalize.scalafmtPathChooserTitle())
    .dialogDescription(ScalaCodeStyleLocalize.scalafmtPathChooserTitle())
    .fileChooserDescriptor(FileChooserDescriptorFactory.createSingleFileNoJarsDescriptor().withExtensionFilter("conf"))
    .build()
  private val pathBox = pathController.getComponent

  private val statusLabel: Label = Label.create()
  private val createButton: Button = Button.create(ScalaCodeStyleLocalize.scalafmtCreate(), _ => check(createConfig = true))
  private val checkButton: Button = Button.create(ScalaCodeStyleLocalize.scalafmtCheck(), _ => check(createConfig = false))
  private val preview: DockLayout = DockLayout.create(Space.NONE)

  private val session = new ConfigurationResolutionSession

  private val component: Component = {
    pathBox.setPlaceholder(ScalaCodeStyleLocalize.scalafmtPathPlaceholder(ScalafmtDynamicConfigService.DefaultConfigurationFileName))
    pathBox.addValueListener { event =>
      reset()
      onChange.accept(Option(event.getValue).getOrElse("").trim)
    }
    createButton.setVisible(false)

    val layout = VerticalLayout.create(Space.MEDIUM)
    layout.add(FormBuilder.create().addLabeled(ScalaCodeStyle.SCALAFMT_CONFIG_PATH.getTitle.map(_ + ":"), pathBox).build())
    layout.add(HorizontalLayout.create(Space.MEDIUM).add(checkButton).add(createButton).add(statusLabel))
    layout.add(preview)
    // another tab is opened, or the settings are closed
    layout.addDetachListener(_ => if (session.isActive) reset())
    layout
  }

  @RequiredUIAccess
  override def getComponent: Component = component

  @RequiredUIAccess
  override def setValue(value: String): Unit =
    if (value != path) {
      pathBox.setValue(value, false)
      reset()
    }

  private def path: String = Option(pathBox.getValue).getOrElse("").trim

  /**
   * What was found out belongs to another path.
   */
  @RequiredUIAccess
  private def reset(): Unit = {
    session.cancel()
    statusLabel.setText(LocalizeValue.empty())
    createButton.setVisible(false)
    preview.removeAll()
  }

  @RequiredUIAccess
  private def check(createConfig: Boolean): Unit = {
    val project = DataManager.getInstance().getDataContext(component).getData(Project.KEY)
    if (project == null) return

    reset()
    statusLabel.setText(ScalaCodeStyleLocalize.scalafmtLoading())

    val modalityState = Application.get().getCurrentModalityState
    session.start { request =>
      ScalafmtSettingsConfigResolver.resolveConfigAsync(
        project,
        path,
        onLoaded = config => request.invokeLaterIfCurrent(modalityState, project)(showConfig(project, config)),
        onFinished = completion => request.invokeLaterIfCurrent(modalityState, project) {
          session.finish(request)
          showCompletion(completion)
        },
        createConfig
      )
    }
  }

  @RequiredUIAccess
  private def showConfig(project: Project, config: Option[LoadedConfig]): Unit = {
    createButton.setVisible(config.isEmpty)
    config.foreach { loaded =>
      val editorBox = Application.get().getInstance(classOf[EditorBoxBuilderFactory])
        .create(project)
        .text(loaded.originalText)
        .multiline()
        .viewer()
        .editorFont()
        .build()
      preview.center(editorBox)
    }
  }

  @RequiredUIAccess
  private def showCompletion(completion: Completion): Unit =
    statusLabel.setText(completion match {
      case Completion.Cancelled => ScalaCodeStyleLocalize.scalafmtCancelled()
      case Completion.Failed(_) => ScalaCodeStyleLocalize.scalafmtFailed()
      case Completion.Resolved(Left(Failure(error, _))) => errorText(error)
      // the default version is used then
      case Completion.Resolved(Right(_)) if createButton.isVisible => ScalaCodeStyleLocalize.scalafmtNotFound()
      case Completion.Resolved(Right(Version(version, true))) => ScalaCodeStyleLocalize.scalafmtVersionDefault(version.toString)
      case Completion.Resolved(Right(Version(version, false))) => ScalaCodeStyleLocalize.scalafmtVersion(version.toString)
    })

  private def errorText(error: ConfigResolveError): LocalizeValue = error match {
    case ConfigFileNotFound(_) => ScalaCodeStyleLocalize.scalafmtNotFound()
    case ConfigParseError(_, cause) => ScalaCodeStyleLocalize.scalafmtParseFailed(String.valueOf(cause.getMessage))
    case ConfigCyclicDependenciesError(_, _) => ScalaCodeStyleLocalize.scalafmtCyclicIncludes()
    case ConfigScalafmtResolveError(cause) => ScalaCodeStyleLocalize.scalafmtVersionNotResolved(cause.version.toString)
  }
}
