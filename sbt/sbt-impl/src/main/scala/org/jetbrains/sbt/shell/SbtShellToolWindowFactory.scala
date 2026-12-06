package org.jetbrains.sbt.shell

import consulo.annotation.component.ExtensionImpl

import consulo.ui.ex.action.{ActionGroup, ActionManager, KeyboardShortcut}
import consulo.ui.ex.keymap.KeymapManager
import consulo.ui.event.details.{KeyCode, KeyStroke, ModifiedInputDetails}
import consulo.application.ApplicationManager
import consulo.logging.Logger
import consulo.application.dumb.DumbAware
import consulo.localize.LocalizeValue
import consulo.project.Project
import consulo.ui.annotation.RequiredUIAccess
import consulo.ui.ex.toolWindow.{ToolWindow, ToolWindowAnchor}
import consulo.project.ui.wm.ToolWindowFactory
import consulo.project.ui.wm.ToolWindowManager
import consulo.ui.ex.BadgeIconSupplier
import consulo.ui.image.Image
import consulo.ui.layout.DockLayout
import consulo.ui.ex.content.{Content, ContentFactory}
import org.jetbrains.annotations.{Nls, NotNull}
import org.jetbrains.plugins.scala.extensions.{invokeLater, schedulePeriodicTask}
import org.jetbrains.sbt.api.icons.Icons
import org.jetbrains.sbt.shell.SbtShellToolWindowFactory.Log
import org.jetbrains.sbt.{SbtBundle, SbtUtil}

import java.util.concurrent.TimeUnit

/**
  * Creates the sbt shell toolwindow, which is docked at the bottom of sbt projects.
  *
  */
@ExtensionImpl(id = "sbt-shell-toolwindow")
class SbtShellToolWindowFactory extends ToolWindowFactory with DumbAware {
  override def getId: String = SbtShellToolWindowFactory.ID

  override def getAnchor: ToolWindowAnchor = ToolWindowAnchor.BOTTOM

  override def getIcon: Image = Icons.SBT_SHELL_TOOL_WINDOW

  override def getDisplayName: LocalizeValue = LocalizeValue.of(SbtShellToolWindowFactory.Title)

  override def canCloseContents: Boolean = false

  override def isDoNotActivateOnStart: Boolean = true

  /**
   * @note usage of "badge is originally inspired by "Build" tool window
   *       (see [[com.intellij.build.BuildContentManagerImpl]])
   */
  private val ToolWindowIconSupplier = new BadgeIconSupplier(Icons.SBT_SHELL_TOOL_WINDOW)

  /**
   * NOTE: when a new project is created this returns false<br>
   * In this case [[org.jetbrains.sbt.project.ShowSbtShellAfterCreatingNewProject]] explicitly activates the tool window
   */
  override def shouldBeAvailable(project: Project): Boolean =
    SbtUtil.isSbtProject(project)

  // called once per project open
  @RequiredUIAccess
  override def init(project: Project, toolWindow: ToolWindow): Unit = {
    Log.debug("init")
    toolWindow.setDisplayName(LocalizeValue.of(SbtShellToolWindowFactory.Title))
    toolWindow.setIcon(ToolWindowIconSupplier.getOriginalIcon)

    // upstream: ActivateToolWindowAction.Manager.getActionIdForToolWindow - the same id rule in Consulo (internal class)
    val actionId = "Activate" + toolWindow.getId.replace(" ", "") + "ToolWindow"
    addShortcuts(actionId)
  }

  private def addShortcuts(actionId: String): Unit = {
    val keymapManager = KeymapManager.getInstance()

    val defaultShortcut =
      new KeyboardShortcut(KeyStroke.pressed(KeyCode.S, ModifiedInputDetails.Modifier.SHIFT, ModifiedInputDetails.Modifier.CTRL), null)

    val defaultKeymap = keymapManager.getKeymap(KeymapManager.DEFAULT_IDEA_KEYMAP)
    if (defaultKeymap != null && !defaultKeymap.getShortcuts(actionId).contains(defaultShortcut)) {
      defaultKeymap.addShortcut(actionId, defaultShortcut)
    }

    // NetBeans SaveAll is the only conflicting shortcut, and has the alternative ctrl+s
    // so I think it's low impact to just remove this one conflict
    val netbeansKeymap = keymapManager.getKeymap("NetBeans 6.5")
    if (netbeansKeymap != null) {
      netbeansKeymap.removeShortcut("SaveAll", defaultShortcut)
    }
  }

  // called once per project open, is not called during sbt shell restart OR close/open etc...
  @RequiredUIAccess
  override def createToolWindowContent(project: Project, toolWindow: ToolWindow): Unit = {
    Log.debug("createToolWindowContent")
    scheduleIconUpdate(project, toolWindow)

    SbtProcessManager.forProject(project).initAndRunAsync()
  }

  private def scheduleIconUpdate(project: Project, toolWindow: ToolWindow): Unit =
    schedulePeriodicTask(500L, TimeUnit.MILLISECONDS, toolWindow.getContentManager) {
      invokeLater {
        if (!project.isDisposed) {
          val isAlive = !project.isDisposed && SbtProcessManager.forProject(project).isAlive
          val icon = ToolWindowIconSupplier.getLiveIndicatorIcon(isAlive)
          toolWindow.setIcon(icon)
        }
      }
    }

}

object SbtShellToolWindowFactory {

  private val Log = Logger.getInstance(getClass)

  @Nls
  def Title: String = SbtBundle.message("sbt.shell.title")
  val ID = "sbt-shell-toolwindow"

  // TODO: we could pass ToolWindow directly to ProcessManager ans SbtShellRunner
  def instance(implicit project: Project): Option[ToolWindow] = {
    val result = for {
      manager <- Option(ToolWindowManager.getInstance(project))
      window <- Option(manager.getToolWindow(ID))
    } yield window

    if (result.isEmpty) {
      // upstream: returns a MockToolWindow in unit test mode
      if (ApplicationManager.getApplication.isUnitTestMode) {
        return None
      }

      Log.error(s"Failed to create sbt shell toolwindow content for $project.")
    }

    result
  }

  /** the input of the running shell */
  private def shellComponent(project: Project): Option[consulo.ui.Component] = {
    val sbtManager = SbtProcessManager.forProject(project)
    if (!sbtManager.isAlive) None
    else sbtManager.terminalConsole.map(_.getUIComponent).orElse {
      for {
        shellRunner <- sbtManager.shellRunner
        view <- Option(shellRunner.getConsoleView)
        component <- Option(view.getUIPreferredFocusableComponent)
      } yield component
    }
  }

  private[shell] def initUi(
    project: Project,
    actionGroup: ActionGroup,
    component: => consulo.ui.Component,
  ): Unit =
    SbtShellToolWindowFactory.instance(using project).foreach { toolWindow =>
      invokeLater {
        val content = createToolWindowContent(project, actionGroup, component)
        setContent(toolWindow, content)
      }
    }

  private[shell] def setContent(toolWindow: ToolWindow, @NotNull content: Content): Unit = {
    Log.trace("setContent")
    val twContentManager = toolWindow.getContentManager
    twContentManager.removeAllContents(true)
    twContentManager.addContent(content)
  }

  @RequiredUIAccess
  private def createToolWindowContent(
    project: Project,
    actionGroup: ActionGroup,
    component: consulo.ui.Component
  ): Content = {
    Log.debug("createToolWindowContent")
    val projectName = project.getName

    val actionToolBar = ActionManager.getInstance().createActionToolbar("sbt-shell-toolbar", actionGroup, false)

    val mainPanel = DockLayout.create()
    mainPanel.left(actionToolBar.getUIComponent)
    mainPanel.center(component)
    actionToolBar.setTargetUIComponent(mainPanel)

    //noinspection ScalaExtractStringToBundle
    val content = ContentFactory.getInstance.createUIContent(mainPanel, "sbt-shell-toolwindow-content", true)
    content.setTabName(projectName)
    content.setDisplayName(projectName)
    content.setToolwindowTitle(projectName)
    // focus sbt shell input when opening toolWindow with shortcut. #SCL-13225
    content.setUIPreferredFocusedComponent(() => shellComponent(project).getOrElse(mainPanel))

    content
  }
}
