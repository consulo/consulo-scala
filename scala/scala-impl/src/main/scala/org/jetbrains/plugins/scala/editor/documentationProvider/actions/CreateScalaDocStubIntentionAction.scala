package org.jetbrains.plugins.scala.editor.documentationProvider.actions

import org.jetbrains.plugins.scala.api.ScalaFileType
import consulo.language.editor.intention.preview.IntentionPreviewInfo
import consulo.language.Language
import consulo.language.editor.intention.ElementIntentionTool
import consulo.language.editor.intention.IntentionContext
import consulo.language.editor.intention.IntentionExample
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.annotation.component.ExtensionImpl

import consulo.localize.LocalizeValue
import consulo.language.editor.inspection.PriorityAction.Priority
import consulo.language.editor.inspection.PriorityAction
import consulo.application.dumb.DumbAware
import consulo.language.psi.{PsiElement, PsiFile}
import org.jetbrains.plugins.scala.api.ScalaLanguage
import org.jetbrains.plugins.scala.editor.ScalaEditorBundle
import org.jetbrains.plugins.scala.extensions.{&, ElementType, Parent}
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes
import org.jetbrains.plugins.scala.lang.psi.api.statements.{ScEnumCase, ScEnumCases}
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.ScDocCommentOwner

@ExtensionImpl
final class CreateScalaDocStubIntentionAction
  extends ElementIntentionTool
    with PriorityAction
    with DumbAware {
  override def getId: String = "scala.CreateScalaDocStubIntentionAction"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array.empty

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.createScalaDocStubDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.createScalaDocStubBefore(), ScalaIntentionLocalize.createScalaDocStubAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaEditorBundle.message("add.scaladoc.intention.action.family.name"))

  private def textString: String = ScalaEditorBundle.message("add.scaladoc.intention.action.text")

  //Setting priority to LOW primarily to move it below "Add type annotation action"
  //Because the latter seems to be a more frequent action
  override def getPriority: PriorityAction.Priority = Priority.LOW

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (context.file.getLanguage.isKindOf(ScalaLanguage.INSTANCE) && isAvailable(element)) LocalizeValue.of(textString) else null

  private def isAvailable(element: PsiElement): Boolean =
    findDocOwner(element) match {
      case Some((location, _)) =>
        location.docComment.isEmpty
      case None =>
        false
    }

  private def findDocOwner(element: PsiElement): Option[(ScDocCommentOwner, ScDocCommentOwner)] =
    element match {
      case ElementType(ScalaTokenTypes.tIDENTIFIER) & Parent(docOwner: ScDocCommentOwner) =>
        docOwner match {
          case (_: ScEnumCase) & Parent(cses: ScEnumCases) =>
            if (cses.declaredElements.length > 1) None else Some((cses, docOwner))
          case _ => Some((docOwner, docOwner))
        }
      case _ =>
        None
    }

  // If false is returned, the action itself is responsible for starting write action
  override def startInWriteAction(): Boolean = false

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val editor = context.editor
    val docOwner = findDocOwner(element)
    docOwner.foreach { case (loc, owner) =>
      CreateScalaDocStubAction.createStub(loc, owner, editor.getDocument)
    }
  }

  override protected def generatePreview(context: IntentionContext): IntentionPreviewInfo = {
    applyFix(context)
    IntentionPreviewInfo.DIFF
  }

  override def getElementToMakeWritable(currentFile: PsiFile): PsiElement = currentFile
}
