package org.jetbrains.plugins.scala.lang.refactoring.util

import consulo.codeEditor.Editor
import consulo.codeEditor.event.{CaretEvent, CaretListener, VisibleAreaEvent, VisibleAreaListener}
import consulo.codeEditor.util.EditorUtil
import consulo.disposer.{Disposable, Disposer}
import consulo.document.event.{DocumentEvent, DocumentListener}
import consulo.fileEditor.event.{FileEditorManagerEvent, FileEditorManagerListener}
import consulo.project.Project
import consulo.codeEditor.EditorPopupHelper
import consulo.localize.LocalizeValue
import consulo.language.psi.PsiElement
import consulo.language.editor.inject.EditorWindow
import consulo.language.editor.refactoring.ui.ConflictsDialogDescriptor
import consulo.ui.{HtmlLabel, LightPopup, Point2D, PopupOptions, PopupPosition, PopupStyle}
import consulo.ui.annotation.RequiredUIAccess
import consulo.util.collection.MultiMap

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
    createWarningBalloon(project, messages.mkString("\n"))
    CompletableFuture.completedFuture(java.lang.Boolean.TRUE) //this means that we do nothing, only show balloon
  }

  private def createWarningBalloon(project: Project, message: String): Unit = {
    project.getUIAccess.give(() => showWarningBalloon(project, message))
  }

  @RequiredUIAccess
  private def showWarningBalloon(project: Project, message: String): Unit = {
    val topLevelEditor = EditorWindow.getTopLevelEditor(editor)
    if (topLevelEditor.isDisposed) return

    val bestLocation = EditorPopupHelper.getInstance.guessBestPopupLocation(topLevelEditor)
    val point: Point2D = bestLocation.getUIPoint
    val y: Int = point.y - editor.getLineHeight * 2
    val balloon = LightPopup.create(PopupOptions.builder.position(PopupPosition.TOP).disableRequestFocus().build)
    balloon.addStyle(PopupStyle.WARNING)
    //noinspection ReferencePassedToNls
    balloon.setContent(HtmlLabel.create(LocalizeValue.of(message)))

    // the warning is about the caret line as it was, so it goes away as soon as the user goes on in the editor
    val editorListeners = Disposable.newDisposable("BalloonConflictsReporter")
    var closed = false

    def closeBalloon(): Unit = {
      if (!closed) {
        closed = true
        Disposer.dispose(editorListeners)
        balloon.close()
      }
    }

    balloon.addCloseListener(_ => closeBalloon())

    // the editor may be released or hidden behind another tab without any of the events below
    Disposer.register(editorListeners, () => closeBalloon())
    EditorUtil.disposeWithEditor(topLevelEditor, editorListeners)
    project.getMessageBus.connect(editorListeners).subscribe(classOf[FileEditorManagerListener], new FileEditorManagerListener {
      override def selectionChanged(event: FileEditorManagerEvent): Unit = closeBalloon()
    })

    topLevelEditor.getCaretModel.addCaretListener(new CaretListener {
      override def caretPositionChanged(event: CaretEvent): Unit = closeBalloon()
    }, editorListeners)

    topLevelEditor.getDocument.addDocumentListener(new DocumentListener {
      override def documentChanged(event: DocumentEvent): Unit = closeBalloon()
    }, editorListeners)

    topLevelEditor.getScrollingModel.addVisibleAreaListener(new VisibleAreaListener {
      override def visibleAreaChanged(event: VisibleAreaEvent): Unit = {
        val oldRectangle = event.getOldRectangle
        if (oldRectangle != null && oldRectangle.y != event.getNewRectangle.y) {
          closeBalloon()
        }
      }
    }, editorListeners)

    balloon.showAt(topLevelEditor.getContentUIComponent, point.x, y, editor.getLineHeight * 2)
  }
}