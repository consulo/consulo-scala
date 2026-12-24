package org.jetbrains.plugins.scala.lang.refactoring.extractTrait

import consulo.language.editor.refactoring.classMember.MemberInfoModel
import consulo.language.editor.refactoring.ui.MemberSelectionPanelBase
import org.jetbrains.annotations.Nls
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.ScMember
import org.jetbrains.plugins.scala.lang.refactoring.ui.ScalaMemberSelectionTableBase

import java.util

class ScalaExtractMembersSelectionPanel(@Nls title: String,
                                        memberInfo: util.List[ScalaExtractMemberInfo],
                                        abstractColumnHeader: String)
        extends MemberSelectionPanelBase[ScMember, ScalaExtractMemberInfo, ScalaMemberSelectionTableBase[ScMember, ScalaExtractMemberInfo]](
          title,
          new ScalaExtractMemberSelectionTable(memberInfo, ExtractTraitInfoModel, abstractColumnHeader)
        )

class ScalaExtractMemberSelectionTable(memberInfos: util.Collection[ScalaExtractMemberInfo],
                                       memberInfoModel: MemberInfoModel[ScMember, ScalaExtractMemberInfo],
                                       abstractColumnHeader: String)
        extends ScalaMemberSelectionTableBase[ScMember, ScalaExtractMemberInfo](memberInfos, memberInfoModel, abstractColumnHeader) {

}
