package org.jetbrains.plugins.scala.lang.refactoring.changeSignature

import consulo.language.editor.refactoring.changeSignature.FormParameterRowEditor
import consulo.localize.LocalizeValue
import consulo.ui.annotation.RequiredUIAccess
import org.jetbrains.plugins.scala.ScalaBundle

class ScalaChangeSignatureRowEditor @RequiredUIAccess()(item: ScalaParameterTableModelItem,
                                                        dialog: ScalaChangeSignatureDialog,
                                                        editable: Boolean,
                                                        canStartNewClause: Boolean)
  extends FormParameterRowEditor(dialog.project) {

  private val fileType = dialog.getFileType

  if (editable) {
    addText(LocalizeValue.of(ScalaBundle.message("parameter.label.name")), item.parameter.getName, fileType, item.parameter.setName(_))
    addCodeFragment(LocalizeValue.of(ScalaBundle.message("parameter.label.type")), item.typeCodeFragment, fileType)
    addCommitter(() => item.typeText = dialog.fragmentText(item.typeCodeFragment))

    if (!item.isEllipsisType && item.parameter.getOldIndex == -1) {
      nextRow()
      addCodeFragment(LocalizeValue.of(ScalaBundle.message("parameter.label.default.value")), item.defaultValueCodeFragment, fileType)
      addCommitter(() => item.parameter.defaultValue = dialog.fragmentText(item.defaultValueCodeFragment))
    }
  }

  if (canStartNewClause) {
    nextRow()
    addCheckBox(LocalizeValue.localizeTODO("Starts a new parameter clause"), item.startsNewClause, value => item.startsNewClause = value.booleanValue)
  }
}
