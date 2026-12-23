package org.jetbrains.plugins.scala.lang.refactoring.introduceVariable

import consulo.language.editor.template.TemplateManager
import consulo.language.editor.template.TemplateState
import consulo.application.ApplicationManager
import consulo.language.editor.WriteCommandAction.writeCommandAction
import consulo.undoRedo.{ProjectUndoManager, StartMarkAction}
import consulo.document.event.{DocumentEvent, DocumentListener}
import consulo.codeEditor.markup.RangeHighlighter
import consulo.codeEditor.{Editor, ScrollType}
import consulo.disposer.Disposer
import consulo.localize.LocalizeValue
import consulo.project.Project
import consulo.document.util.TextRange
import consulo.virtualFileSystem.VirtualFile
import consulo.language.psi.{PsiDocumentManager, PsiElement, PsiFile, PsiNamedElement}
import consulo.language.psi.scope.LocalSearchScope
import consulo.content.scope.SearchScope
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.editor.refactoring.introduce.inplace.InplaceVariableIntroducer
import consulo.ui.{CheckBox, Component, HorizontalAlignment, Label, Space, UIAccess}
import consulo.ui.annotation.RequiredUIAccess
import consulo.ui.layout.{HorizontalLayout, VerticalLayout}
import consulo.ui.style.ComponentColors
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.extensions.{ObjectExt, PsiElementExt, inWriteAction}
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes
import org.jetbrains.plugins.scala.lang.psi.ScalaPsiUtil
import org.jetbrains.plugins.scala.lang.psi.api.ScalaPsiElement
import org.jetbrains.plugins.scala.lang.psi.api.base.patterns.ScTypedPatternLike
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScExpression, ScForBinding}
import org.jetbrains.plugins.scala.lang.psi.api.statements._
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.ScNamedElement
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory._
import org.jetbrains.plugins.scala.lang.psi.types.{ScType, TypePresentationContext}
import org.jetbrains.plugins.scala.lang.refactoring.ui.TypeAnnotationsSettingsLink
import org.jetbrains.plugins.scala.lang.refactoring.util.{BalloonConflictsReporter, ScalaNamesUtil, ScalaVariableValidator, ValidationReporter}
import org.jetbrains.plugins.scala.project.ProjectContext
import org.jetbrains.plugins.scala.settings.ScalaApplicationSettings
import org.jetbrains.plugins.scala.settings.annotations._
import org.jetbrains.plugins.scala.util._
import org.jetbrains.plugins.scala.api.util._
import org.jetbrains.plugins.scala.language.util._
import org.jetbrains.plugins.scala.rt.util._
import org.jetbrains.plugins.scala.shared.util._

import scala.annotation.nowarn
import scala.collection.immutable.ArraySeq
import scala.collection.mutable

class ScalaInplaceVariableIntroducer(expr: ScExpression,
                                     maybeSelectedType: Option[ScType],
                                     namedElement: PsiNamedElement,
                                     replaceAll: Boolean,
                                     forceInferType: Boolean)
                                    (implicit project: Project, editor: Editor)
  extends InplaceVariableIntroducer[ScExpression](namedElement, editor, project, ScalaBundle.message("introduce.variable.title"), Array.empty, expr) {

  implicit def projectContext: ProjectContext = project

  import ScalaInplaceVariableIntroducer._

  private var myVarCheckbox: CheckBox = scala.compiletime.uninitialized
  private var mySpecifyTypeChb: CheckBox = scala.compiletime.uninitialized
  private var myDeclarationStartOffset: Int = 0
  private val newDeclaration = findDeclaration(namedElement)
  private var myCheckIdentifierListener: Option[DocumentListener] = None
  private val myFile: PsiFile = namedElement.getContainingFile
  private val myBalloonPanel: VerticalLayout = VerticalLayout.create(Space.NONE, HorizontalAlignment.CENTER)
  private var nameIsValid: Boolean = true
  private val isForBinding: Boolean = newDeclaration.exists(_.is[ScForBinding])
  private val initialName = ScalaNamesUtil.scalaName(namedElement)

  private val myLabel = Label.create()
  private val myLabelPanel = VerticalLayout.create(Space.NONE, HorizontalAlignment.CENTER)

  private val myChbPanel = VerticalLayout.create()
  private val typePanel = HorizontalLayout.create()

  private val needTypeDefault: Boolean = needsTypeAnnotation(namedElement, expr, forceInferType)

  newDeclaration.foreach(setDeclaration)

  private def checkIdentifierListener(): DocumentListener = new DocumentListener {
    override def documentChanged(e: DocumentEvent): Unit = {
      commitDocument()
      val range = new TextRange(myCaretRangeMarker.getStartOffset, myCaretRangeMarker.getEndOffset)
      if (range.getLength == 0 && ProjectUndoManager.getInstance(myProject).isUndoInProgress) {}
      else {
        val input = myCaretRangeMarker.getDocument.getText(range)
        val numberOfSpaces = input.lastIndexOf(' ') + 1
        val maybeDeclaration = findDeclarationAt(range.getStartOffset + numberOfSpaces)

        val named: Option[ScNamedElement] = namedElement(maybeDeclaration)
        if (named.isDefined) {
          maybeDeclaration.foreach(setDeclaration)
          if (nameIsValid != (named.isDefined && isIdentifier(input.trim, myFile.getLanguage))) {
            nameIsValid = !nameIsValid
          }
          resetBalloonPanel(nameIsValid)
        } else {
          nameIsValid = false
          resetBalloonPanel(nameIsValid)
        }
      }
    }
  }

  private def namedElement(maybeDeclaration: Option[PsiElement]): Option[ScNamedElement] = maybeDeclaration.flatMap {
    case value: ScValue => value.declaredElements.headOption
    case variable: ScVariable => variable.declaredElements.headOption
    case forBinding: ScForBinding => forBinding.pattern.bindings.headOption
    case _ => None
  }

  private def findDeclarationAt(offset: Int): Option[PsiElement] =
    findDeclaration(myFile.findElementAt(offset))

  private def getDeclaration: Option[PsiElement] = findDeclarationAt(myDeclarationStartOffset)

  private def setDeclaration(declaration: PsiElement): Unit = {
    myDeclarationStartOffset = declaration.getTextRange.getStartOffset
  }

  private def commitDocument(): Unit = {
    PsiDocumentManager.getInstance(myProject).commitDocument(myEditor.getDocument)
  }

  private def needInferType =
    if (mySpecifyTypeChb != null) mySpecifyTypeChb.getValue.booleanValue
    else needTypeDefault

  override def getInitialName: String = initialName

  @RequiredUIAccess
  override protected def getComponent: Component = {
    if (!isForBinding) {
      myVarCheckbox = CheckBox.create(LocalizeValue.of(ScalaBundle.message("introduce.variable.declare.as.var")))
      myVarCheckbox.setFocusable(false)
      myVarCheckbox.addValueListener(_ => {
        writeCommandAction(myProject)
          .withName(getCommandName)
          .withGroupId(getCommandName)
          .run(() => {
            val asVar = myVarCheckbox.getValue.booleanValue
            getDeclaration.collect {
              case value: ScValue if asVar => (value, createVarFromValDeclaration(value))
              case variable: ScVariableDefinition if !asVar => (variable, createValFromVarDefinition(variable))
            }.map {
              case (declaration, replacement) => declaration.replace(replacement)
            }.foreach(setDeclaration)

            commitDocument()
          })
      })
    }

    maybeSelectedType
      .filterNot(_ => forceInferType)
      .foreach { selectedType =>
        mySpecifyTypeChb = CheckBox.create(LocalizeValue.of(ScalaBundle.message("introduce.variable.specify.type.explicitly")))
        mySpecifyTypeChb.setFocusable(false)
        mySpecifyTypeChb.setValue(needTypeDefault)
        mySpecifyTypeChb.addValueListener(_ => handleSpecifyTypeCheckboxChange(selectedType))
      }

    myCheckIdentifierListener = Some(checkIdentifierListener())
    myCheckIdentifierListener.foreach { listener =>
      myEditor.getDocument.addDocumentListener(listener): @nowarn("cat=deprecation")
    }

    setBalloonPanel(nameIsValid = true)
    myBalloonPanel
  }

  private def handleSpecifyTypeCheckboxChange(selectedType: ScType): Unit = {
    val greedyToRight = mutable.WeakHashMap[RangeHighlighter, Boolean]()

    def setGreedyToRightToFalse(): Unit = {
      val highlighters: Array[RangeHighlighter] = myEditor.getMarkupModel.getAllHighlighters
      for (highlighter <- highlighters; if checkRange(highlighter.getStartOffset, highlighter.getEndOffset))
        greedyToRight += (highlighter -> highlighter.isGreedyToRight)
    }

    def resetGreedyToRightBack(): Unit = {
      val highlighters: Array[RangeHighlighter] = myEditor.getMarkupModel.getAllHighlighters
      for (highlighter <- highlighters; if checkRange(highlighter.getStartOffset, highlighter.getEndOffset))
        highlighter.setGreedyToRight(greedyToRight(highlighter))
    }

    def checkRange(start: Int, end: Int): Boolean = {
      val named: Option[ScNamedElement] = namedElement(getDeclaration)
      if (named.isDefined) {
        val nameRange = named.get.getNameIdentifier.getTextRange
        nameRange.getStartOffset == start && nameRange.getEndOffset <= end
      } else false
    }

    def addTypeAnnotation(selectedType: ScType): Unit = {
      getDeclaration.foreach {
        case declaration@(_: ScDeclaredElementsHolder | _: ScForBinding) =>
          implicit val tpc: TypePresentationContext = TypePresentationContext(declaration)
          val declarationCopy = declaration.copy.asInstanceOf[ScalaPsiElement]
          val fakeDeclaration = createDeclaration(selectedType, "x", isVariable = false, "", declaration)

          val first  = fakeDeclaration.findFirstChildByType(ScalaTokenTypes.tCOLON).get
          val last   = fakeDeclaration.findFirstChildByType(ScalaTokenTypes.tASSIGN).get
          val assign = declarationCopy.findFirstChildByType(ScalaTokenTypes.tASSIGN).get
          declarationCopy.addRangeAfter(first, last, assign)
          assign.delete()

          val replaced = declaration.replace(declarationCopy)
          ScalaPsiUtil.adjustTypes(replaced)
          setDeclaration(replaced)
          commitDocument()
        case _ =>
      }
    }

    def removeTypeAnnotation(): Unit = {
      getDeclaration.foreach {
        case holder: ScDeclaredElementsHolder =>
          val colon  = holder.findFirstChildByType(ScalaTokenTypes.tCOLON).get
          val assign = holder.findFirstChildByType(ScalaTokenTypes.tASSIGN).get
          val newWhiteSpace = holder.addBefore(createWhitespace, assign)
          holder.getNode.removeRange(colon.getNode, newWhiteSpace.getNode)
          setDeclaration(holder)
          commitDocument()
        case forBinding: ScForBinding if forBinding.pattern.is[ScTypedPatternLike] =>
          val colon = forBinding.pattern.findFirstChildByType(ScalaTokenTypes.tCOLON).get
          forBinding.pattern.getNode.removeRange(colon.getNode, null)
          setDeclaration(forBinding)
          commitDocument()
        case _ =>
      }
    }

    writeCommandAction(myProject)
      .withName(getCommandName)
      .withGroupId(getCommandName)
      .run(() => {
        commitDocument()
        setGreedyToRightToFalse()
        if (needInferType) {
          addTypeAnnotation(selectedType)
        } else {
          removeTypeAnnotation()
        }
      })

    ApplicationManager.getApplication.runReadAction(new Runnable {
      override def run(): Unit = {
        if (needTypeDefault) resetGreedyToRightBack()
      }
    })
  }

  @RequiredUIAccess
  private def setUpTypePanel(): HorizontalLayout = {
    if (mySpecifyTypeChb != null) {
      typePanel.add(mySpecifyTypeChb)

      val link = TypeAnnotationsSettingsLink.create(project)
      link.addHyperlinkListener(_ => {
        // the listener runs on the ui the link is shown in, and the reset stays on that ui
        val uiAccess = UIAccess.current()
        uiAccess.give(() => {
          if (mySpecifyTypeChb.getValue.booleanValue != needTypeDefault) {
            mySpecifyTypeChb.setValue(needTypeDefault)
          }
        })
      })

      typePanel.add(link)
    }

    typePanel
  }

  @RequiredUIAccess
  private def setBalloonPanel(nameIsValid: Boolean): Unit = {
    this.nameIsValid = nameIsValid

    Seq[Component](myVarCheckbox, setUpTypePanel()).filter(_ != null).foreach { chb =>
      myChbPanel.add(chb)
      chb.setEnabled(nameIsValid)
    }

    myLabel.setText(LocalizeValue.of(ScalaBundle.message("introduce.variable.identifier.is.not.valid")))
    myLabel.setForegroundColor(ComponentColors.ERROR_FOREGROUND)
    myLabelPanel.add(myLabel)

    myBalloonPanel.add(myLabelPanel)
    myBalloonPanel.add(myChbPanel)
    myLabelPanel.setVisible(!nameIsValid)
    myChbPanel.setVisible(nameIsValid)
  }

  @RequiredUIAccess
  private def resetBalloonPanel(nameIsValid: Boolean): Unit = {
    def isBulkUpdate = myEditor.getDocument.isInBulkUpdate

    if (myBalloon == null || myBalloonTracker == null || Disposer.isDisposed(myBalloonTracker) || isBulkUpdate) return
    myLabelPanel.setVisible(!nameIsValid)
    myChbPanel.setVisible(nameIsValid)
    Seq(myVarCheckbox, mySpecifyTypeChb).filter(_ != null).foreach(_.setEnabled(nameIsValid))
    myBalloonTracker.revalidate()
  }

  protected override def moveOffsetAfter(success: Boolean): Unit = {
    try {
      if (success) {
        if (myExprMarker != null) {
          val startOffset: Int = myExprMarker.getStartOffset
          val elementAt: PsiElement = myFile.findElementAt(startOffset)
          if (elementAt != null) {
            myEditor.getCaretModel.moveToOffset(elementAt.getTextRange.getEndOffset)
          }
          else {
            myEditor.getCaretModel.moveToOffset(myExprMarker.getEndOffset)
          }
        } else
          getDeclaration.foreach { declaration =>
            myEditor.getCaretModel.moveToOffset(declaration.getTextRange.getEndOffset)
          }
      } else if (getDeclaration.isDefined && !ProjectUndoManager.getInstance(myProject).isUndoInProgress) {
        val revertInfo = myEditor.getUserData(ScalaIntroduceVariableHandler.REVERT_INFO)
        if (revertInfo != null) {
          inWriteAction {
            myEditor.getDocument.replaceString(0, myFile.getTextLength, revertInfo.fileText)
          }
          myEditor.getCaretModel.moveToOffset(revertInfo.caretOffset)
          myEditor.getScrollingModel.scrollToCaret(ScrollType.MAKE_VISIBLE)
        }
      }
    }
    finally {
      getOccurrenceMarkers.forEach { occurenceMarker =>
        occurenceMarker.dispose()
      }
      if (getExprMarker != null) getExprMarker.dispose()
    }
  }

  protected override def getReferencesSearchScope(file: VirtualFile): SearchScope = {
    new LocalSearchScope(myElementToRename.getContainingFile)
  }

  protected override def checkLocalScope(): PsiElement = {
    val scope = new LocalSearchScope(myElementToRename.getContainingFile)
    val elements: Array[PsiElement] = scope.getScope
    PsiTreeUtil.findCommonParent(elements*)
  }

  protected override def startRename: StartMarkAction = {
    StartMarkAction.start(myEditor.getDocument, myProject, getCommandName)
  }

  override def finish(success: Boolean): Unit = {
    myCheckIdentifierListener.foreach {
      myEditor.getDocument.removeDocumentListener
    }

    if (mySpecifyTypeChb != null && !isForBinding)
      ScalaApplicationSettings.getInstance.INTRODUCE_VARIABLE_EXPLICIT_TYPE = mySpecifyTypeChb.getValue.booleanValue

    try {
      val named = namedElement(getDeclaration).orNull
      val templateState: TemplateState = TemplateManager.getInstance(myEditor.getProject).getTemplateState(myEditor)
      if (named != null && templateState != null) {
        val occurrences = (0 until templateState.getSegmentsCount)
          .map(templateState.getSegmentRange)
          .to(ArraySeq)
        val validator: ScalaVariableValidator = ScalaVariableValidator(myFile, named, occurrences)

        val reporter = new ValidationReporter(myProject, new BalloonConflictsReporter(myEditor), validator)
        reporter.isOK(named.name, replaceAll)
      }
    }
    catch {
      //templateState can contain null private fields
      case _: NullPointerException =>
    }
    finally {
      myEditor.getSelectionModel.removeSelection()
    }
    super.finish(success)
  }
}

object ScalaInplaceVariableIntroducer {

  private[introduceVariable] def needsTypeAnnotation(anchor: PsiElement,
                                                     expression: ScExpression,
                                                     forceType: Boolean,
                                                     fromDialogMode: Boolean = false): Boolean =
    if (!forceType) {
      if (expression == null || !expression.isValid) false
      else if (fromDialogMode) ScalaApplicationSettings.getInstance.INTRODUCE_VARIABLE_EXPLICIT_TYPE
      else ScalaTypeAnnotationSettings(anchor.getProject).isTypeAnnotationRequiredFor(
        Declaration(Visibility.Default), Location(anchor), Some(Expression(expression)))
    } else true

  private def findDeclaration(element: PsiElement) =
    element.nonStrictParentOfType(Seq(classOf[ScForBinding], classOf[ScDeclaredElementsHolder]))
}
