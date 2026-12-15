package org.jetbrains.plugins.scala.lang.findUsages.rules

import consulo.util.concurrent.coroutine.Coroutine
import consulo.navigation.{Navigatable, NavigateOptions, NavigationRequest, NavigationResult}
import consulo.ui.image.Image
import consulo.language.editor.util.NavigationItemFileStatus
import consulo.language.editor.CommonDataKeys
import consulo.dataContext.{DataSink, UiDataProvider}
import consulo.component.util.Iconable
import consulo.language.icon.IconDescriptorUpdaters
import consulo.virtualFileSystem.status.FileStatus
import consulo.language.psi.{SmartPointerManager, SmartPsiElementPointer}
import consulo.usage.UsageInfo
import consulo.usage.{UsageGroup, UsageView}
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.ScMember


/**
 * @param myName using it as a parameter to handle `val` pattern definitions:
 *               whole `val` definition is a member but without a name (example: `val (x, y) = (1, 2)`
 */
private abstract class ScalaDeclarationUsageGroupBase(member: ScMember, private val myName: String) extends UsageGroup with UiDataProvider {
  private val myIcon: Image = IconDescriptorUpdaters.getIcon(member, Iconable.ICON_FLAG_VISIBILITY | Iconable.ICON_FLAG_READ_STATUS)

  private val myClassPointer: SmartPsiElementPointer[ScMember] =
    SmartPointerManager.getInstance(member.getProject).createSmartPsiElementPointer(member)

  override def getIcon: Image = myIcon

  def getPresentableGroupText: String

  override def getText(view: UsageView): String = getPresentableGroupText

  override def update(): Unit = {}

  private def getElementSafe: ScMember = myClassPointer.getElement

  override def isValid: Boolean = {
    val psiClass = getElementSafe
    psiClass != null && psiClass.isValid
  }

  override def navigateAsync(): Coroutine[NavigationRequest, NavigationResult] =
    Navigatable.navigationTo((_: NavigationRequest) => (if (isValid) getElementSafe else null): Navigatable)

  override def calcNavigateOptions(): NavigateOptions = NavigateOptions.of(isValid)

  override def uiDataSnapshot(sink: DataSink): Unit = {
    sink.`lazy`(CommonDataKeys.PSI_ELEMENT, () => getElementSafe)
    sink.`lazy`(UsageView.USAGE_INFO_KEY, () => {
      val element = getElementSafe
      if (element == null) null
      else new UsageInfo(element)
    })
  }

  override def hashCode: Int = myName.hashCode

  override def equals(other: Any): Boolean = other match {
    case that: ScalaDeclarationUsageGroupBase if getClass == other.getClass =>
      myName == that.myName
    case _ => false
  }

  override def compareTo(usageGroup: UsageGroup): Int =
    getPresentableGroupText.compareToIgnoreCase(usageGroup.getText(null))

  override def getFileStatus: FileStatus =
    if (isValid) NavigationItemFileStatus.get(getElementSafe)
    else null
}
