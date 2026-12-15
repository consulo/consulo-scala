package org.jetbrains.plugins.scala.lang.psi.light

import consulo.util.concurrent.coroutine.Coroutine
import consulo.navigation.{NavigateOptions, NavigationRequest, NavigationResult}
import consulo.document.util.TextRange
import consulo.language.psi.{NavigatablePsiElement, PsiElement, PsiFile}

trait NavigablePsiElementWrapper[E <: NavigatablePsiElement] extends NavigatablePsiElement {
  val delegate: E

  override final def navigateAsync(): Coroutine[NavigationRequest, NavigationResult] =
    delegate.navigateAsync()

  override final def calcNavigateOptions(): NavigateOptions =
    delegate.calcNavigateOptions()

  override def getPrevSibling: PsiElement =
    delegate.getPrevSibling

  override def getNextSibling: PsiElement =
    delegate.getNextSibling

  override def getTextRange: TextRange =
    delegate.getTextRange

  override def getTextOffset: Int =
    delegate.getTextOffset

  override def getContainingFile: PsiFile =
    delegate.getContainingFile
}
