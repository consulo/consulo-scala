package org.jetbrains.plugins.scala.debugger

import java.util.concurrent.CompletableFuture
import consulo.util.concurrent.coroutine.Coroutine
import consulo.navigation.{NavigateOptions, NavigationRequest, NavigationResult}
import com.intellij.java.debugger.SourcePosition
import consulo.codeEditor.Editor
import consulo.language.psi.{PsiElement, PsiFile}

private abstract class AbstractScalaSourcePosition(delegate: SourcePosition) extends SourcePosition {
  override def getFile: PsiFile = delegate.getFile
  override def getElementAt: PsiElement = delegate.getElementAt
  override def getLine: Int = delegate.getLine
  override def getOffset: Int = delegate.getOffset
  override def openEditorAsync(requestFocus: Boolean): CompletableFuture[Editor] = delegate.openEditorAsync(requestFocus)
  override def navigateAsync(): Coroutine[NavigationRequest, NavigationResult] = delegate.navigateAsync()
  override def calcNavigateOptions(): NavigateOptions = delegate.calcNavigateOptions()
}
