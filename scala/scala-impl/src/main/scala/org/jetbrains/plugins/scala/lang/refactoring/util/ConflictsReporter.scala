package org.jetbrains.plugins.scala.lang.refactoring.util

import consulo.codeEditor.Editor
import consulo.project.Project
import consulo.codeEditor.EditorPopupHelper
import consulo.localize.LocalizeValue
import consulo.ui.NotificationType
import consulo.ui.ex.popup.{Balloon, JBPopupFactory}
import consulo.language.psi.PsiElement
import consulo.language.editor.refactoring.ui.ConflictsDialogDescriptor
import consulo.ui.ex.RelativePoint
import consulo.util.collection.MultiMap
import org.jetbrains.plugins.scala.extensions.invokeLater

import java.awt.Point
import java.util.concurrent.CompletableFuture

trait ConflictsReporter {
  /**
   * @return completes on the UI thread with whether to go on despite the conflicts
   */
  def reportConflicts(project: Project, conflicts: Seq[(PsiElement, String)]): CompletableFuture[java.lang.Boolean]
}

trait EmptyConflictsReporter extends ConflictsReporter {
  override def reportConflicts(project: Project, conflicts: Seq[(PsiElement, String)]): CompletableFuture[java.lang.Boolean] =
    CompletableFuture.completedFuture(java.lang.Boolean.FALSE)
}

trait DialogConflictsReporter extends ConflictsReporter {
  override def reportConflicts(project: Project, conflicts: Seq[(PsiElement, String)]): CompletableFuture[java.lang.Boolean] = {
    val result = MultiMap.createSet[PsiElement, LocalizeValue]()
    conflicts.foreach {
      case (element, message) => result.putValue(element, LocalizeValue.of(message))
    }

    new ConflictsDialogDescriptor(project, result, null, true, false).showAsync()
  }
}

class BalloonConflictsReporter(editor: Editor) extends ConflictsReporter {

  override def reportConflicts(project: Project, conflicts: Seq[(PsiElement, String)]): CompletableFuture[java.lang.Boolean] = {
    val messages = conflicts.map(_._2).toSet
    createWarningBalloon(messages.mkString("\n"))
    CompletableFuture.completedFuture(java.lang.Boolean.TRUE) //this means that we do nothing, only show balloon
  }

  private def createWarningBalloon(message: String): Unit = {
    invokeLater {
      val popupFactory = JBPopupFactory.getInstance
      val bestLocation = RelativePoint.from(EditorPopupHelper.getInstance.guessBestPopupLocation(editor))
      val screenPoint: Point = bestLocation.getScreenPoint
      val y: Int = screenPoint.y - editor.getLineHeight * 2
      //noinspection ReferencePassedToNls
      val builder = popupFactory.createHtmlTextBalloonBuilder(message, NotificationType.WARNING, null)
      val balloon: Balloon = builder.setFadeoutTime(-1).setShowCallout(false).createBalloon
      balloon.show(new RelativePoint(new Point(screenPoint.x, y)), Balloon.Position.above)
    }
  }
}