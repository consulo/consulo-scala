package org.jetbrains.plugins.scala.codeInsight
package intention
package declarations

import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.editor.intention.SingleFixIntentionTool
import consulo.language.Language
import consulo.language.editor.intention.IntentionContext
import consulo.language.editor.intention.IntentionExample
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.localize.LocalizeValue
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import consulo.annotation.component.ExtensionImpl

import consulo.language.editor.intention.preview.IntentionPreviewInfo
import consulo.application.ReadAction
import consulo.application.util.HtmlChunk
import consulo.language.editor.WriteCommandAction
import consulo.undoRedo.{FinishMarkAction, ProjectUndoManager, StartMarkAction}
import consulo.ui.ex.awt.Messages
import consulo.codeEditor.EditorColors
import consulo.colorScheme.{EditorColorsManager, EditorFontType}
import consulo.codeEditor.markup.{HighlighterLayer, HighlighterTargetArea}
import consulo.document.Document
import consulo.codeEditor.{Editor, EditorPopupHelper}
import consulo.fileEditor.FileEditorManager
import consulo.application.progress.ProgressManager
import consulo.project.Project
import consulo.ui.ex.awtUnsafe.TargetAWT
import consulo.ui.ex.popup.JBPopupFactory
import consulo.ui.ex.popup.event.{JBPopupListener, LightweightWindowEvent}
import consulo.document.util.TextRange
import consulo.util.lang.StringUtil
import com.intellij.java.language.psi.{PsiClass, PsiField, PsiMethod, PsiModifier, PsiModifierList}
import consulo.language.psi.{PsiComment, PsiDocumentManager, PsiElement, PsiFile, PsiNameIdentifierOwner, PsiParserFacade, PsiReference, PsiWhiteSpace, SmartPointerManager}
import consulo.language.codeStyle.CodeStyleManager
import consulo.language.psi.search.ReferencesSearch
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.editor.refactoring.ui.ConflictsDialogDescriptor
import consulo.language.editor.refactoring.ui.RefactoringUIUtil
import consulo.util.collection.MultiMap
import org.jetbrains.annotations.Nls
import org.jetbrains.plugins.scala.codeInsight.intention.declarations.ChangeAccessModifierIntention._
import org.jetbrains.plugins.scala.extensions.{PsiNamedElementExt, _}
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes
import org.jetbrains.plugins.scala.lang.psi.api.base.ScMethodLike
import org.jetbrains.plugins.scala.lang.psi.api.expr.ScExpression
import org.jetbrains.plugins.scala.lang.psi.api.statements.{ScDeclaredElementsHolder, ScPatternDefinition}
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.templates.ScTemplateBody
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.{ScMember, ScObject}
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory
import org.jetbrains.plugins.scala.lang.refactoring.changeSignature.changeInfo.ScalaChangeInfo
import org.jetbrains.plugins.scala.lang.refactoring.changeSignature.{ScalaChangeSignatureProcessor, ScalaParameterInfo}
import org.jetbrains.plugins.scala.lang.resolve.ResolveUtils

import consulo.logging.Logger
import consulo.util.lang.ControlFlowException

import java.util.concurrent.CompletableFuture
import javax.swing.ListSelectionModel
import scala.jdk.CollectionConverters._

@ExtensionImpl
class ChangeAccessModifierIntention extends SingleFixIntentionTool {
  override def getId: String = "scala.ChangeAccessModifierIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array.empty

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.changeAccessModifierDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.changeAccessModifierBefore(), ScalaIntentionLocalize.changeAccessModifierAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ChangeAccessModifierIntention.familyName)

  private def getMemberDescription(member: ScMember): Option[String] = member match {
    case idOwner: PsiNameIdentifierOwner => Option(idOwner.getNameIdentifier).map(_.getText)
    case holder: ScDeclaredElementsHolder if holder.declaredNames.nonEmpty => Some(holder.declaredNames.mkString(", "))
    case pattern: ScPatternDefinition => Some(pattern.pList.getText)
    case _ => None
  }

  private def findMember(elem: PsiElement): Option[ScMember] = {
    def isAssign(psiElement: PsiElement): Boolean =
      psiElement.elementType == ScalaTokenTypes.tASSIGN

    elem.withParents
      .takeWhile {
        case _: PsiFile => false
        case _: ScExpression => false
        case _: ScTemplateBody => false
        case _: PsiComment => false
        case _ => true
      }
      .takeWhile {
        e =>
          // never show the intention if the caret is left of an =
          !isAssign(e) && !e.getPrevSiblingNotWhitespaceComment.toOption.exists(isAssign)
      }
      .collectFirst { case member: ScMember => member}
  }

  /**
   * @return the member at the caret, or the one which ends at the caret
   */
  private def findMember(context: IntentionContext): Option[ScMember] =
    if (!IntentionContext.canModify(context.file) || context.findLeaf() == null) None
    else Iterator(context.offset, context.offset - 1)
      .flatMap(offset => Option(context.file.findElementAt(offset)))
      .flatMap(findMember)
      .find(member => getMemberDescription(member).isDefined && availableModifiers(member).nonEmpty)

  override protected def getFixName(context: IntentionContext): LocalizeValue =
    findMember(context) match {
      case Some(member) =>
        availableModifiers(member) match {
          case Seq(one) => LocalizeValue.of(ScalaCodeInsightBundle.message("make.0.1", getMemberDescription(member).getOrElse(""), one))
          case _ => LocalizeValue.of(actionName)
        }
      case None => null
    }

  override def getElementToMakeWritable(currentFile: PsiFile): PsiElement = currentFile

  override def startInWriteAction = false

  override protected def applyFix(context: IntentionContext): Unit =
    for {
      member <- findMember(context)
      file <- member.containingFile
    } {
      availableModifiers(member) match {
        case Seq(one) => directlySetModifier(member, one)
        case possibleModifiers => startUpdatingModifier(member, possibleModifiers, file, context.project, context.editor)
      }
    }

  override protected def generatePreview(context: IntentionContext): IntentionPreviewInfo =
    findMember(context) match {
      case Some(member) =>
        availableModifiers(member) match {
          case Seq(one) =>
            setModifier(member.getModifierList, one)(using context.project)
            IntentionPreviewInfo.DIFF
          case possibleModifiers =>
            new IntentionPreviewInfo.Html(HtmlChunk.text(
              ScalaCodeInsightBundle.message(
                "change.access.modifier.preview",
                getMemberDescription(member).getOrElse(""),
                possibleModifiers.map("'" + _ + "'").mkString(", ")
              )
            ))
        }
      case None =>
        IntentionPreviewInfo.EMPTY
    }

  private def directlySetModifier(member: ScMember, modifier: String): Unit = {
    val modifierList = member.getModifierList
    val conflicts = checkForConflicts(member, modifier)
    conflicts.foreach(processWithConflicts(modifierList, modifier, _))
  }

  private def startUpdatingModifier(member: ScMember, possibleModifiers: Seq[String], file: PsiFile, project: Project, editor: Editor): Unit = {
    val modifierList = member.getModifierList

    val document = editor.getDocument
    val modifierRange = modifierList
        .accessModifier
        .fold(TextRange.from(modifierList.getTextRange.getStartOffset, 0))(_.getTextRange)
    val model = editor.getCaretModel
    val curCursorPos = model.getOffset
    val originalCursorPositionMarker = document.createRangeMarker(curCursorPos, curCursorPos)
    model.moveToOffset(modifierRange.getStartOffset)

    val markAction =
      try StartMarkAction.start(document, project, actionName)
      catch {
        case e: StartMarkAction.AlreadyStartedException =>
          //noinspection ReferencePassedToNls
          Messages.showErrorDialog(project, e.getMessage, StringUtil.toTitleCase(actionName))
          return
      }

    val lvAttr = EditorColorsManager.getInstance.getGlobalScheme.getAttributes(EditorColors.LIVE_TEMPLATE_ATTRIBUTES)
    val highlighter = editor.getMarkupModel.addRangeHighlighter(
      modifierRange.getStartOffset, modifierRange.getEndOffset,
      HighlighterLayer.LAST + 1, lvAttr, HighlighterTargetArea.EXACT_RANGE
    )
    highlighter.setGreedyToRight(true)
    highlighter.setGreedyToLeft(true)
    val updater = new ModifierTextUpdater(file, document, modifierRange, actionName)
    val memberPointer = SmartPointerManager.createPointer(member)
    val popup = JBPopupFactory.getInstance
      .createPopupChooserBuilder(possibleModifiers.asJava)
      .setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
      .setSelectedValue(possibleModifiers.head, true)
      .setAccessibleName(ScalaCodeInsightBundle.message("title.change.modifier"))
      .setMovable(false)
      .setResizable(false)
      .setRequestFocus(true)
      .setFont(TargetAWT.to(editor.getColorsScheme.getFont(EditorFontType.PLAIN)))
      .setItemSelectedCallback(updater.setModifier)
      .addListener(new JBPopupListener() {
        override def onClosed(event: LightweightWindowEvent): Unit = {
          highlighter.dispose()
          model.moveToOffset(originalCursorPositionMarker.getStartOffset)
          if (!event.isOk) {
            FinishMarkAction.finish(project, document, markAction)
            updater.undoChange(true)
          }
        }
      })
      .setNamerForFiltering(_.toString)
      .setItemChosenCallback(modifier => {
        updater.undoChange(false)
        PsiDocumentManager.getInstance(project).commitDocument(document)
        updater.setModifier(modifier)
        // do not commit document now: checkForConflicts should have original content
        // while the editor should display the updated content to prevent flicker
        // the in-place mark is finished once the conflicts are answered and the modifier is changed
        var changed: CompletableFuture[?] = CompletableFuture.completedFuture(null)
        try {
          for {
            m <- Option(memberPointer.getElement)
            modifierList <- Option(m.getModifierList)
          } {
            checkForConflicts(member, modifier) match {
              case None =>
                updater.undoChange(true)
              case Some(conflicts) =>
                if (conflicts.nonEmpty) {
                  updater.undoChange(true)
                  PsiDocumentManager.getInstance(project).commitDocument(document)
                  changed = processWithConflicts(modifierList, modifier, conflicts)
                } else {
                  updater.undoChange(false)
                  PsiDocumentManager.getInstance(project).commitDocument(document)
                  changeModifier(modifierList, modifier, hasConflicts = false)
                }
            }
          }
        } finally {
          changed.whenComplete((_, _) => FinishMarkAction.finish(project, document, markAction))
        }
      })
      .createPopup()
    EditorPopupHelper.getInstance.showPopupInBestPositionFor(editor, popup)
  }

  /**
   * @return completes on the UI thread once the user answered and the modifier is changed, or left as it is
   */
  private def processWithConflicts(modifierList: PsiModifierList, modifier: String, conflicts: Map[PsiElement, String]): CompletableFuture[?] = {
    if (conflicts.isEmpty) {
      changeModifier(modifierList, modifier, hasConflicts = false)
      return CompletableFuture.completedFuture(null)
    }

    confirmInConflictsDialog(modifierList, modifier, conflicts).whenComplete { (ok, _) =>
      if (java.lang.Boolean.TRUE == ok && modifierList.isValid)
        try changeModifier(modifierList, modifier, hasConflicts = true)
        catch {
          case e: Throwable if !ControlFlowException.isControlFlow(e) => ChangeAccessModifierIntention.LOG.error(e)
        }
    }
  }

  private def confirmInConflictsDialog(modifierList: PsiModifierList, modifier: String,
                                       conflicts: Map[PsiElement, String]): CompletableFuture[java.lang.Boolean] = {
    val conflictMap = new MultiMap[PsiElement, LocalizeValue]()
    conflicts.foreach { case (element, message) => conflictMap.putValue(element, LocalizeValue.of(message)) }
    new ConflictsDialogDescriptor(modifierList.getProject, conflictMap, () => changeModifier(modifierList, modifier, hasConflicts = true))
      .showAsync()
  }

  private def changeModifier(modifierList: PsiModifierList, modifier: String, hasConflicts: Boolean): Unit = {
    implicit val project: Project = modifierList.getProject
    val parent = modifierList.getParent
    parent match {
      case method: ScMethodLike if hasConflicts =>
        val changeInfo = ScalaChangeInfo(
          newVisibility = modifier,
          function = method,
          newName = method.name,
          newType =  method.getReturnType.toScType(),
          newParams =  ScalaParameterInfo.allForMethod(method),
          isAddDefaultArgs = false
        )
        val processor = new ScalaChangeSignatureProcessor(changeInfo)
        processor.run()

      case _ =>
        val file = modifierList.getContainingFile
        WriteCommandAction
          .writeCommandAction(file)
          .withName(ScalaCodeInsightBundle.message("change.access.modifier.intention"))
          .run(() => setModifier(modifierList, modifier))
    }
  }

  private def setModifier(modifierList: PsiModifierList, modifier: String)(implicit project: Project): Unit = {
    modifierList.setModifierProperty(modifier, true)
    val whitespace = PsiParserFacade.getInstance(project).createWhiteSpaceFromText(" ")
    val sibling = modifierList.getNextSibling
    if (sibling.is[PsiWhiteSpace]) {
      val parent = modifierList.getParent
      sibling.replace(whitespace)
      CodeStyleManager
        .getInstance(project)
        .reformatRange(parent, modifierList.getTextOffset, modifierList.getNextSibling.getTextOffset)
    }
  }

  private def checkForConflicts(member: ScMember, modifier: String): Option[Map[PsiElement, String]] = {
    implicit val project: Project = member.getProject
    var conflicts = Map.empty[PsiElement, String]
    val modifierList = member.getModifierList
    if (modifierList == null || modifierList.hasModifierProperty(PsiModifier.PRIVATE)) return Some(conflicts)
    val newModifierList = ScalaPsiElementFactory
      .createScalaFileFromText(s"$modifier class a", member).typeDefinitions.head.getModifierList
    val useScope = member.getUseScope

    def getElementsToSearch(member: ScMember): Seq[PsiElement] = member match {
      case holder: ScDeclaredElementsHolder => holder.declaredElements
      case _ => Seq(member)
    }

    val canceled = !ProgressManager.getInstance.runProcessWithProgressSynchronously((() =>
      ReadAction.run(() => {
        for (declaredElement <- getElementsToSearch(member)) {
          val search = ReferencesSearch.search(declaredElement, useScope)
          search.asScala.foreach { (reference: PsiReference) =>
            val referencedElement = reference.getElement
            if (!ResolveUtils.isAccessibleWithNewModifiers(member, referencedElement, newModifierList)) {
              val context = PsiTreeUtil.getParentOfType(referencedElement, classOf[PsiMethod], classOf[PsiField], classOf[PsiClass], classOf[PsiFile])
              if (context != null) {
                val message = ScalaCodeInsightBundle.message(
                  "0.with.1.visibility.is.not.accessible.from.2",
                  RefactoringUIUtil.getDescription(declaredElement, false).get,
                  modifier,
                  RefactoringUIUtil.getDescription(context, true).get
                )
                conflicts += (referencedElement -> message)
              }
            }
          }
        }
      })): Runnable,
      ScalaCodeInsightBundle.message("detecting.possible.conflicts"), true, project)

    if (canceled) None
    else Some(conflicts)
  }
}

object ChangeAccessModifierIntention {
  private val LOG = Logger.getInstance(classOf[ChangeAccessModifierIntention])

  val actionName: String =
    ScalaCodeInsightBundle.message("change.access.modifier.intention")

  // we cannot have the same familyName as the java equivalent
  // so for now we just use the same name but with an s at the end to make modifier plural
  // for text that is shown when pressing alt+enter we still use the singular variant (because plural makes no sense there)
  // use `actionName` for that.
  val familyName: String =
    ScalaCodeInsightBundle.message("change.access.modifier.intention.family")

  private def availableModifiers(member: ScMember): Seq[String] = {
    if (member.isLocal)
      return Seq.empty

    val modifierSeq = Seq.newBuilder[String]

    val accessModifier = member.getModifierList.accessModifier

    if (accessModifier.nonEmpty)
      modifierSeq += "public"
    val containingClass = member.containingClass
    if (containingClass != null && !containingClass.is[ScObject] && !accessModifier.exists(_.isProtected))
      modifierSeq += "protected"
    if (!accessModifier.exists(_.isPrivate))
      modifierSeq += "private"

    // TODO: support the more sophisticated scala access scopes
    /*if (member.containingClass != null) {
      modifierSeq += "private[this]"
      modifierSeq += "protected[this]"
    }

    for (qualifiedName <- member.qualifiedNameOpt) {
      val parts = qualifiedName.split('.').init

      for (part <- parts.reverse.distinct) {
        modifierSeq += s"private[$part]"
        modifierSeq += s"protected[$part]"
      }
    }*/

    modifierSeq.result()
  }

  private class ModifierTextUpdater(val myFile: PsiFile, val myDocument: Document, val range: TextRange, @Nls val myActionName: String) {
    private val sequence: CharSequence = myDocument.getCharsSequence
    private val myExtendLeft = range.getStartOffset > 0 && !StringUtil.isWhiteSpace(sequence.charAt(range.getStartOffset - 1))
    private val myExtendRight = range.getEndOffset < sequence.length && !StringUtil.isWhiteSpace(sequence.charAt(range.getEndOffset))
    private val myOriginalText = sequence.subSequence(range.getStartOffset, range.getEndOffset).toString
    private val myMarker = {
      val marker = myDocument.createRangeMarker(range)
      marker.setGreedyToRight(true)
      marker.setGreedyToLeft(true)
      marker
    }

    def undoChange(viaUndoManager: Boolean): Unit = {
      val project = myFile.getProject
      val fileEditorManager = FileEditorManager.getInstance(project)
      val fileEditor = fileEditorManager.getSelectedEditor(myFile.getVirtualFile)
      val manager = ProjectUndoManager.getInstance(project)
      if (viaUndoManager && manager.isUndoAvailable(fileEditor)) manager.undo(fileEditor)
      else WriteCommandAction.writeCommandAction(myFile).withName(myActionName).run(() => myDocument.replaceString(myMarker.getStartOffset, myMarker.getEndOffset, myOriginalText))
    }

    def setModifier(target: String): Unit = {
      if (target == null) return
      var updatedText = target

      if (myExtendRight)
        updatedText = updatedText + " "

      if (myExtendLeft)
        updatedText = " " + updatedText

      if (target == "public")
        updatedText = ""

      WriteCommandAction.writeCommandAction(myFile)
        .withName(myActionName)
        .run(() => myDocument.replaceString(myMarker.getStartOffset, myMarker.getEndOffset, updatedText))
    }
  }
}
