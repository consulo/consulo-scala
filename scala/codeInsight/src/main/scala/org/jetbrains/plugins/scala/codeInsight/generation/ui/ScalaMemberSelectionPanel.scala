package org.jetbrains.plugins.scala
package codeInsight.generation.ui

import java.{util => ju}

import consulo.language.editor.refactoring.classMember.AbstractMemberInfoModel
import consulo.language.editor.refactoring.ui.MemberSelectionPanelBase
import org.jetbrains.annotations.Nls
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.ScNamedElement
import org.jetbrains.plugins.scala.lang.refactoring.ui._

import scala.jdk.CollectionConverters._

class ScalaMemberSelectionPanel(@Nls title: String, infos: ju.List[ScalaMemberInfo])
                               (model: AbstractMemberInfoModel[ScNamedElement, ScalaMemberInfo])
  extends MemberSelectionPanelBase[ScNamedElement, ScalaMemberInfo, ScalaMemberSelectionTableBase[ScNamedElement, ScalaMemberInfo]](
    title,
    new ScalaMemberSelectionPanel.Table(infos, null)
  ) {

  protected def this(title: String,
                     members: Seq[ScNamedElement],
                     model: AbstractMemberInfoModel[ScNamedElement, ScalaMemberInfo]) =
    this(title, members.map(new ScalaMemberInfo(_)).asJava)(model)

  getTable.setMemberInfoModel(model)

  final def members: Iterable[ScNamedElement] =
    getTable.getSelectedMemberInfos.asScala.map(_.getMember)
}

object ScalaMemberSelectionPanel {

  private final class Table(memberInfos: ju.Collection[ScalaMemberInfo], abstractColumnHeader: String)
    extends ScalaMemberSelectionTableBase[ScNamedElement, ScalaMemberInfo](memberInfos, null, abstractColumnHeader)

}