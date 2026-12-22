package org.jetbrains.plugins.scala.lang.refactoring.introduceParameter

import consulo.project.Project
import consulo.localize.LocalizeValue
import consulo.ui.annotation.RequiredUIAccess
import consulo.ui.layout.{HorizontalLayout, VerticalLayout}
import consulo.ui.{CheckBox, ComboBox, Component, Label, TextBox}
import consulo.language.editor.refactoring.BaseRefactoringProcessor
import consulo.language.editor.ui.{EditorBox, EditorBoxBuilderFactory}
import org.jetbrains.plugins.scala.lang.psi.types.{ScType, TypePresentationContext}
import org.jetbrains.plugins.scala.lang.refactoring._
import org.jetbrains.plugins.scala.lang.refactoring.changeSignature._
import org.jetbrains.plugins.scala.lang.refactoring.changeSignature.changeInfo.ScalaChangeInfo
import org.jetbrains.plugins.scala.lang.refactoring.util.ScalaRefactoringUtil
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.api.ScalaFileType

import java.util

class ScalaIntroduceParameterDialog(method: ScalaMethodDescriptor,
                                    introduceData: ScalaIntroduceParameterData)
                                   (implicit project: Project)
  extends ScalaChangeSignatureDialog(method, false) {

  private var paramNameField: TextBox = scala.compiletime.uninitialized
  private var typeCombobox: ComboBox[String] = scala.compiletime.uninitialized
  private var typeMap: util.LinkedHashMap[String, ScType] = scala.compiletime.uninitialized
  private var replaceOccurrencesChb: CheckBox = scala.compiletime.uninitialized
  private var defaultValuesUsagePanel: DefaultValuesUsagePanel = scala.compiletime.uninitialized
  private var defaultForIntroducedTextField: EditorBox = scala.compiletime.uninitialized

  override def getTitle: LocalizeValue = LocalizeValue.of(ScalaIntroduceParameterHandler.REFACTORING_NAME)

  @RequiredUIAccess
  override protected def createNorthComponent(): Component = {
    val signatureFields = createSignatureFieldsComponent() //to initialize fields
    signatureFields.setVisible(false)
    val northPanel = HorizontalLayout.create()
      .add(createParamNamePanel())
      .add(createParamTypePanel())
      .add(signatureFields)

    VerticalLayout.create()
      .add(northPanel)
      .add(createDefaultArgumentPanel())
  }

  override def createRefactoringProcessor(): BaseRefactoringProcessor = {
    val parameters = splittedItems.map(_.map(_.parameter))
    val changeInfo = ScalaChangeInfo(getVisibility, method.fun, getMethodName, returnType, parameters, isAddDefaultArgs, None)

    val newData = introduceData.copy(paramName = Option(paramNameField.getValue).getOrElse(""), tp = typeMap.get(typeCombobox.getValue),
      replaceAll = replaceOccurrencesChb.getValueOrError.booleanValue, defaultArg = Option(defaultForIntroducedTextField.getValue).getOrElse(""))

    changeInfo.introducedParameterData = Some(newData)
    new ScalaChangeSignatureProcessor(changeInfo)
  }

  @RequiredUIAccess
  override protected def createOptionsComponent(): Component = null

  override protected def isRowEditable: Boolean = false

  override protected def defaultText(item: ScalaParameterTableModelItem): String = ""

  override protected def missingDefaultValueProblem: Option[String] = None

  @RequiredUIAccess
  override def getPreferredFocusedComponent: Component = paramNameField

  @RequiredUIAccess
  private def createParamNamePanel(): Component = {
    paramNameField = TextBox.create(introduceData.paramName)
    paramNameField.setVisibleLength(15)
    paramNameField.addValueListener { _ =>
      val newText: String = Option(paramNameField.getValue).getOrElse("")
      introducedParamTableItem.foreach(_.parameter.setName(newText))
      updateSignature()
    }
    val paramNameLabel = Label.create(LocalizeValue.of(ScalaBundle.message("parameter.label.name")))
    paramNameLabel.setTarget(paramNameField)
    VerticalLayout.create()
      .add(paramNameLabel)
      .add(paramNameField)
  }

  @RequiredUIAccess
  private def createParamTypePanel(): Component = {
    implicit val context: TypePresentationContext = method.getMethod
    typeMap = ScalaRefactoringUtil.getCompatibleTypeNames(introduceData.possibleTypes)
    typeCombobox = ComboBox.create(new util.ArrayList[String](typeMap.keySet))
    if (!typeMap.isEmpty) typeCombobox.setValueByIndex(0)
    val typeLabel = Label.create(LocalizeValue.of(ScalaBundle.message("parameter.label.type")))
    typeLabel.setTarget(typeCombobox)
    typeCombobox.addValueListener { _ =>
      val scType = typeMap.get(typeCombobox.getValue)
      introducedParamTableItem.foreach { item =>
        item.parameter.scType = scType
        item.typeText = scType.codeText
      }
      updateSignature()
    }
    VerticalLayout.create()
      .add(typeLabel)
      .add(typeCombobox)
  }

  @RequiredUIAccess
  override def createDefaultArgumentPanel(): Component = {
    defaultForIntroducedTextField = project.getApplication.getInstance(classOf[EditorBoxBuilderFactory])
      .create(project)
      .text(introduceData.defaultArg)
      .fileType(ScalaFileType.INSTANCE)
      .multiline()
      .build()
    val label = Label.create(LocalizeValue.of(ScalaBundle.message("parameter.label.default.value")))
    label.setTarget(defaultForIntroducedTextField)
    defaultForIntroducedTextField.addValueListener { _ =>
      val text = Option(defaultForIntroducedTextField.getValue).getOrElse("")
      introducedParamTableItem.foreach(_.parameter.defaultValue = text.trim)
    }
    replaceOccurrencesChb = CheckBox.create(LocalizeValue.of(ScalaBundle.message("replace.all.occurrences")))
    replaceOccurrencesChb.setValue(false)
    replaceOccurrencesChb.setVisible(introduceData.occurrences.length > 1)
    defaultValuesUsagePanel = new DefaultValuesUsagePanel("")
    VerticalLayout.create()
      .add(label)
      .add(defaultForIntroducedTextField)
      .add(replaceOccurrencesChb)
      .add(defaultValuesUsagePanel.component)
  }

  private def introducedParamTableItem: Option[ScalaParameterTableModelItem] = {
    parameterItems.find(_.parameter.isIntroducedParameter)
  }

  override protected def getDefaultValuesPanel: DefaultValuesUsagePanel = defaultValuesUsagePanel
}
