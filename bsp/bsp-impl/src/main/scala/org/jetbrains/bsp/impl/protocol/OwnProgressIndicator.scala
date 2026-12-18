package org.jetbrains.bsp.impl.protocol

import consulo.application.progress.{EmptyProgressIndicator, ProgressIndicator, StandardProgressIndicator}
import consulo.component.ProcessCanceledException
import consulo.localize.LocalizeValue
import consulo.ui.ModalityState
import org.jspecify.annotations.Nullable

/**
 * A standalone progress indicator with its own cancellation flag, which subclasses can refine by overriding
 * [[isCanceled]]. The rest of the state is kept by an [[EmptyProgressIndicator]].
 */
private[protocol] class OwnProgressIndicator(modalityState: ModalityState) extends StandardProgressIndicator {
  private val state = new EmptyProgressIndicator(modalityState)
  @volatile private var canceled = false

  def this() = this(ModalityState.nonModal())

  override def cancel(): Unit = canceled = true

  override def isCanceled: Boolean = canceled

  override def checkCanceled(): Unit =
    if (isCanceled) throw new ProcessCanceledException()

  override def start(): Unit = state.start()
  override def stop(): Unit = state.stop()
  override def isRunning: Boolean = state.isRunning
  override def setText(text: LocalizeValue): Unit = state.setText(text)
  override def getText: LocalizeValue = state.getText
  override def setText2(text: LocalizeValue): Unit = state.setText2(text)
  override def getText2: LocalizeValue = state.getText2
  override def getFraction: Double = state.getFraction
  override def setFraction(fraction: Double): Unit = state.setFraction(fraction)
  override def pushState(): Unit = state.pushState()
  override def popState(): Unit = state.popState()
  override def isModal: Boolean = state.isModal
  override def getModalityState: ModalityState = state.getModalityState
  override def setModalityProgress(@Nullable modalityProgress: ProgressIndicator): Unit = state.setModalityProgress(modalityProgress)
  override def isIndeterminate: Boolean = state.isIndeterminate
  override def setIndeterminate(indeterminate: Boolean): Unit = state.setIndeterminate(indeterminate)
  override def isPopupWasShown: Boolean = state.isPopupWasShown
  override def isShowing: Boolean = state.isShowing
}

/** A child of `parent`: canceled together with it, while canceling the child does not cancel the parent. */
private[protocol] final class SensitiveProgressIndicator(parent: ProgressIndicator) extends OwnProgressIndicator(parent.getModalityState) {
  override def isCanceled: Boolean = super.isCanceled || parent.isCanceled
}
