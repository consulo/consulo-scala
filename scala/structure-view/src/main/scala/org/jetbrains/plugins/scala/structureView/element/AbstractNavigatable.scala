package org.jetbrains.plugins.scala.structureView.element

import consulo.navigation.{Navigatable, NavigateOptions, NavigationRequest, NavigationResult}
import consulo.util.concurrent.coroutine.Coroutine
import org.jetbrains.plugins.scala.extensions.ObjectExt

// TODO make private (after decoupling Test)
trait AbstractNavigatable extends Navigatable { self: Element =>
  override def navigateAsync(): Coroutine[NavigationRequest, NavigationResult] =
    navigatable.fold(Navigatable.noNavigation())(_.navigateAsync())

  override def calcNavigateOptions(): NavigateOptions =
    navigatable.fold(NavigateOptions.NONE)(_.calcNavigateOptions())

  private def navigatable = element.asOptionOfUnsafe[Navigatable]
}
