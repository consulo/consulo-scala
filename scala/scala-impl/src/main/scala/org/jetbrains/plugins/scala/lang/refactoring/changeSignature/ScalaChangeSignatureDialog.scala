package org.jetbrains.plugins.scala.lang.refactoring.changeSignature

import consulo.java.impl.refactoring.JavaRefactoringBundle
import consulo.language.editor.FileHighlightingSetting
import consulo.language.editor.highlight.HighlightLevelUtil
import consulo.language.editor.refactoring.BaseRefactoringProcessor
import consulo.language.editor.refactoring.changeSignature.{CallerChooserBase, ChangeSignatureDialogBase, MethodNodeBase, ParameterRowEditor}
import consulo.language.editor.ui.VisibilityPanelBase
import consulo.language.file.LanguageFileType
import consulo.language.psi.PsiCodeFragment
import consulo.localize.LocalizeValue
import consulo.project.Project
import consulo.ui.annotation.RequiredUIAccess
import consulo.ui.layout.{HorizontalLayout, VerticalLayout}
import consulo.ui.{CheckBox, Component, Hyperlink, Label}
import com.intellij.java.language.psi.JavaCodeFragment
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.extensions.invokeLater
import org.jetbrains.plugins.scala.lang.psi.api.base.ScPrimaryConstructor
import org.jetbrains.plugins.scala.lang.psi.api.statements.ScFunction
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createTypeFromText
import org.jetbrains.plugins.scala.lang.psi.impl.source.ScalaCodeFragment
import org.jetbrains.plugins.scala.lang.psi.types._
import org.jetbrains.plugins.scala.lang.refactoring.ScalaNamesValidator.isIdentifier
import org.jetbrains.plugins.scala.lang.refactoring.changeSignature.changeInfo.ScalaChangeInfo
import org.jetbrains.plugins.scala.lang.refactoring.extractMethod.ScalaExtractMethodUtils
import org.jetbrains.plugins.scala.lang.refactoring.ui.{ScalaComboBoxVisibilityPanel, TypeAnnotationsSettingsLink}
import org.jetbrains.plugins.scala.settings.annotations._

import java.util
import java.util.function.Consumer
import scala.collection.mutable
import scala.jdk.CollectionConverters._

//noinspection ConvertNullInitializerToUnderscore
class ScalaChangeSignatureDialog(val method: ScalaMethodDescriptor,
                                 val needSpecifyTypeChb: Boolean)
                                (implicit val project: Project)
  extends ChangeSignatureDialogBase[ScalaParameterInfo,
    ScFunction,
    String,
    ScalaMethodDescriptor,
    ScalaParameterTableModelItem](project, method, false, method.fun) {

  // Must not be initialized with any value!
  // Will be set in createNorthComponent / createOptionsComponent, after the super's constructor.
  // scala.compiletime.uninitialized preserves the values set by these methods.
  private var defaultValuesUsagePanel: DefaultValuesUsagePanel = scala.compiletime.uninitialized
  private var mySpecifyTypeChb: CheckBox = scala.compiletime.uninitialized
  @volatile private var specifyType: java.lang.Boolean = scala.compiletime.uninitialized

  override def getFileType: LanguageFileType = ScalaFileType.INSTANCE

  override protected def createItem(parameterInfo: ScalaParameterInfo): ScalaParameterTableModelItem = {
    implicit val p: Project = myProject
    val fun = myMethod.fun
    val info = Option(parameterInfo).getOrElse(ScalaParameterInfo(myProject))

    val paramTypeCodeFragment = ScalaCodeFragment(info.typeText(using fun), fun.getParent, fun)
    val defaultValueCodeFragment = ScalaCodeFragment(info.getDefaultValue, fun.getParent, fun)

    Seq(paramTypeCodeFragment, defaultValueCodeFragment)
      .foreach(HighlightLevelUtil.forceRootHighlighting(_, FileHighlightingSetting.SKIP_HIGHLIGHTING))

    defaultValueCodeFragment.setVisibilityChecker(JavaCodeFragment.VisibilityChecker.EVERYTHING_VISIBLE)

    val newClauseParams = myMethod.parameters.flatMap(_.headOption).drop(1)
    val startsNewClause = parameterInfo != null && newClauseParams.contains(parameterInfo)

    new ScalaParameterTableModelItem(info, paramTypeCodeFragment, defaultValueCodeFragment, startsNewClause)(using fun)
  }

  override def createCallerChooser(title: LocalizeValue,
                                   previousRoot: MethodNodeBase[ScFunction],
                                   callback: Consumer[util.Set[ScFunction]]): CallerChooserBase[ScFunction] = null

  override def createRefactoringProcessor(): BaseRefactoringProcessor = {
    val parameters = splittedItems.map(_.map(_.parameter))

    val changeInfo =
      ScalaChangeInfo(getVisibility, method.fun, getMethodName, returnType, parameters, isAddDefaultArgs, Some(Option(specifyType).forall(_.booleanValue)))

    new ScalaChangeSignatureProcessor(changeInfo)
  }

  @RequiredUIAccess
  override protected def createNorthComponent(): Component = {
    VerticalLayout.create()
      .add(createSignatureFieldsComponent())
      .add(createDefaultArgumentPanel())
  }

  @RequiredUIAccess
  protected def createSignatureFieldsComponent(): Component = {
    val component = super.createNorthComponent()
    getMethodName match {
      case "apply" | "unapply" | "unapplySeq" | "update" => Option(myNameBox).foreach(_.setEnabled(false))
      case _ =>
    }
    component
  }

  @RequiredUIAccess
  protected def createDefaultArgumentPanel(): Component = {
    val label = Label.create(LocalizeValue.of(ScalaBundle.message("parameter.label.default.value")))
    defaultValuesUsagePanel = new DefaultValuesUsagePanel("")

    HorizontalLayout.create()
      .add(label)
      .add(defaultValuesUsagePanel.component)
  }

  @RequiredUIAccess
  override protected def createOptionsComponent(): Component = {
    val specifyTypePanel = createTypePanel()
    if (needSpecifyTypeChb) specifyTypePanel else null
  }

  @RequiredUIAccess
  override def createVisibilityControl(): VisibilityPanelBase[String] = new ScalaComboBoxVisibilityPanel(getVisibility)

  override def createReturnTypeCodeFragment(): PsiCodeFragment = {
    val text = method.returnTypeText
    val child = method.fun
    val fragment = ScalaCodeFragment(text, child.getParent, child)
    HighlightLevelUtil.forceRootHighlighting(fragment, FileHighlightingSetting.SKIP_HIGHLIGHTING)
    fragment
  }

  @RequiredUIAccess
  override protected def createRowEditor(item: ScalaParameterTableModelItem): ParameterRowEditor =
    new ScalaChangeSignatureRowEditor(item, this, isRowEditable, canStartNewClause(item))

  protected def isRowEditable: Boolean = true

  private def canStartNewClause(item: ScalaParameterTableModelItem): Boolean =
    parameterItems.headOption.exists(_ ne item)

  @RequiredUIAccess
  override protected def getRowPresentation(item: ScalaParameterTableModelItem): LocalizeValue = {
    val name = item.parameter.name
    val typeTxt = item.typeText
    val nameAndType =
      if (name == "" && typeTxt == "") ""
      else ScalaExtractMethodUtils.typedName(name, typeTxt)
    val clausePrefix = if (item.startsNewClause && canStartNewClause(item)) ")(" else ""
    LocalizeValue.of(s"$clausePrefix$nameAndType${defaultText(item)}")
  }

  protected def defaultText(item: ScalaParameterTableModelItem): String = {
    val defaultValue = fragmentText(item.defaultValueCodeFragment)
    if (defaultValue.nonEmpty) " = " + defaultValue else ""
  }

  private[changeSignature] def fragmentText(fragment: PsiCodeFragment): String = getFragmentText(fragment)

  private def needsTypeAnnotation(method: ScalaMethodDescriptor, visibilityString: String = getVisibility): Boolean = {
    val element = method.fun
    ScalaTypeAnnotationSettings(element.getProject).isTypeAnnotationRequiredFor(
      Declaration(element, Visibility(visibilityString)),
      Location(element),
      Some(Definition(element))
    )
  }

  override def calculateSignature(): String = {
    def nameAndType(item: ScalaParameterTableModelItem) = {
      if (item.parameter.name == "") ""
      else ScalaExtractMethodUtils.typedName(item.parameter.name, item.typeText)
    }

    def itemText(item: ScalaParameterTableModelItem) = item.keywordsAndAnnotations + nameAndType(item)

    val visibility = getVisibility
    val prefix = method.fun match {
      case fun: ScFunction =>
        val name = if (!fun.isConstructor) getMethodName else "this"
        s"$visibility def $name"
      case pc: ScPrimaryConstructor => s"class ${pc.getClassNameText} $visibility"
      case _ => ""
    }
    val paramsText = splittedItems.map(_.map(itemText).mkString("(", ", ", ")")).mkString

    val retTypeText = returnTypeText

    val needType =
      if (!needSpecifyTypeChb) true
      else Option(specifyType).map(_.booleanValue).getOrElse(needsTypeAnnotation(method, visibility))

    val typeAnnot =
      if (retTypeText.isEmpty || !needType) ""
      else s": $retTypeText"

    s"$prefix$paramsText$typeAnnot"
  }

  @RequiredUIAccess
  override def validateAndCommitData(): LocalizeValue = {
    val paramItems = parameterItems
    val problems = mutable.ListBuffer.empty[String]

    if (myReturnTypeCodeFragment != null) {
      if (myReturnTypeCodeFragment.getText.isEmpty)
        problems += JavaRefactoringBundle.message("changeSignature.no.return.type")
      else if (returnTypeText.isEmpty)
        problems += JavaRefactoringBundle.message("changeSignature.wrong.return.type", myReturnTypeCodeFragment.getText)
    }

    val paramNames = paramItems.map(_.parameter.name)
    val nameEditable = myNameBox != null && myNameBox.isEnabled
    val names = if (nameEditable) getMethodName +: paramNames else paramNames
    problems ++= names.collect {
      case name if !isIdentifier(name) => s"$name is not a valid scala identifier"
    }

    val namesWithIndices = paramNames.zipWithIndex
    for {
      (name, idx) <- namesWithIndices
      (name2, idx2) <- namesWithIndices
      if name == name2 && idx < idx2
    } {
      problems += ScalaBundle.message("change.signature.parameters.same.name.{0}", name)
    }
    paramItems.foreach(_.updateType(problems))

    paramItems.foreach {
      case item if item.parameter.isRepeatedParameter && !splittedItems.flatMap(_.lastOption).contains(item) =>
        problems += ScalaBundle.message("change.signature.vararg.should.be.last.in.clause")
      case _ =>
    }

    problems ++= missingDefaultValueProblem

    if (problems.isEmpty) null
    else LocalizeValue.of(problems.distinct.mkString("\n"))
  }

  protected def missingDefaultValueProblem: Option[String] = {
    val missing = parameterItems.exists { item =>
      item.parameter.oldIndex < 0 && fragmentText(item.defaultValueCodeFragment).isEmpty
    }
    if (!missing) None
    else if (isAddDefaultArgs) Some(ScalaBundle.message("default.value.is.missing.default.arguments"))
    else Some(ScalaBundle.message("default.value.is.missing.method.calls"))
  }

  @RequiredUIAccess
  override def updateSignature(): Unit = {
    super.updateSignature()

    if (getDefaultValuesPanel != null) {
      if (parameterItems.exists(_.typeText.endsWith("*"))) getDefaultValuesPanel.forceIsModifyCalls()
      else getDefaultValuesPanel.release()
    }
  }

  protected def getDefaultValuesPanel: DefaultValuesUsagePanel = defaultValuesUsagePanel

  protected def isAddDefaultArgs: Boolean = Option(getDefaultValuesPanel).exists(_.isAddDefaultArgs)

  protected def returnTypeText: String = Option(myReturnTypeCodeFragment).fold("")(_.getText)

  protected def returnType: ScType =
    Option(myReturnTypeCodeFragment).flatMap { fragment =>
      createTypeFromText(fragment.getText, fragment.getContext, fragment)
    }.getOrElse(api.Any)

  protected def splittedItems: Seq[Seq[ScalaParameterTableModelItem]] = {
    def inner(items: Seq[ScalaParameterTableModelItem]): Seq[Seq[ScalaParameterTableModelItem]] = {
      if (items.isEmpty) return Seq(items)

      val index = items.tail.indexWhere(_.startsNewClause)
      if (index < 0) Seq(items)
      else {
        val (firstClause, rest) = items.splitAt(index + 1)
        firstClause +: inner(rest)
      }
    }
    inner(parameterItems)
  }

  protected def parameterItems: Seq[ScalaParameterTableModelItem] = getItems.asScala.toSeq

  @RequiredUIAccess
  private def createTypePanel(): Component = {
    mySpecifyTypeChb = CheckBox.create(LocalizeValue.of(ScalaBundle.message("specify.result.type")))

    val typePanel = HorizontalLayout.create()
      .add(mySpecifyTypeChb)
      .add(setUpHyperLink())

    setUpSpecifyTypeChb()
    setUpVisibilityListener()

    typePanel
  }

  @RequiredUIAccess
  private def setUpHyperLink(): Hyperlink = {
    val link = TypeAnnotationsSettingsLink.create(project)

    link.addHyperlinkListener(_ => {
      invokeLater {
        resetSpecifyType()
      }
    })

    link
  }

  private def setUpVisibilityListener(): Unit = {
    Option(myVisibilityPanel).foreach(_.addListener(_ => resetSpecifyType()))
  }

  @RequiredUIAccess
  private def setUpSpecifyTypeChb(): Unit = {
    mySpecifyTypeChb.setValue(needsTypeAnnotation(method), false)
    specifyType = mySpecifyTypeChb.getValueOrError

    mySpecifyTypeChb.addValueListener(_ => {
      specifyType = mySpecifyTypeChb.getValueOrError
      updateSignature()
    })
  }

  @RequiredUIAccess
  private def resetSpecifyType(): Unit = {
    mySpecifyTypeChb.setValue(needsTypeAnnotation(method), false)
    specifyType = mySpecifyTypeChb.getValueOrError
    updateSignature()
  }
}
