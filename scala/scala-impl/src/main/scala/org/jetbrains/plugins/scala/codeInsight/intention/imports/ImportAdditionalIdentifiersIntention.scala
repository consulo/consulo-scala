package org.jetbrains.plugins.scala.codeInsight.intention.imports

import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.Language
import consulo.language.editor.intention.ElementIntentionTool
import consulo.language.editor.intention.IntentionContext
import consulo.language.editor.intention.IntentionExample
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.localize.LocalizeValue

import consulo.annotation.component.ExtensionImpl

import consulo.language.editor.intention.preview.{IntentionPreviewInfo, IntentionPreviewUtils}
import consulo.codeEditor.Editor
import consulo.project.Project
import consulo.language.psi.{PsiDocumentManager, PsiElement, PsiWhiteSpace}
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.base.ScStableCodeReference
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.imports.ScImportExpr
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory

import scala.annotation.tailrec

/**
  * Jason Zaugg
  */

@ExtensionImpl
class ImportAdditionalIdentifiersIntention extends ElementIntentionTool {
  override def getId: String = "scala.ImportAdditionalIdentifiersIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupImport())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.importAdditionalIdentifiersDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.importAdditionalIdentifiersBefore(), ScalaIntentionLocalize.importAdditionalIdentifiersAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.import.additional.identifiers"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.project, context.editor, element)) LocalizeValue.of(ScalaBundle.message("import.additional.identifiers.from.qualifier")) else null

  private def isAvailable(project: Project, editor: Editor, element: PsiElement): Boolean =
    check(project, editor, element).isDefined

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    if (element.isValid) check(project, editor, element).foreach(_.apply())
  }

  override def startInWriteAction(): Boolean = false

  override protected def generatePreview(context: IntentionContext): IntentionPreviewInfo = {
    val project = context.project
    val editor = context.editor
    val element = context.findLeaf()
    check(project, editor, element) match {
      case Some(action) =>
        action()
        IntentionPreviewInfo.DIFF
      case None => IntentionPreviewInfo.EMPTY
    }
  }

  @tailrec
  private def check(project: Project, editor: Editor, element: PsiElement): Option[() => Unit] = {
    element match {
      case _: PsiWhiteSpace if element.getPrevSibling != null &&
        editor.getCaretModel.getOffset == element.getPrevSibling.getTextRange.getEndOffset =>
        val prev = element.getContainingFile.findElementAt(element.getPrevSibling.getTextRange.getEndOffset - 1)
        check(project, editor, prev)
      case null => None
      case ChildOf(id: ScStableCodeReference) if id.nameId == element =>
        id.getParent match {
          case imp@ScImportExpr.qualifier(qualifier) if imp.selectorSet.isEmpty =>
            val doIt = () => {
              val name = s"${qualifier.getText}.{${id.nameId.getText}}"

              IntentionPreviewUtils.write { () =>
                val replaced = imp.replace(ScalaPsiElementFactory.createImportExprFromText(name, element))
                val document = editor.getDocument
                val documentManager = PsiDocumentManager.getInstance(project)
                documentManager.doPostponedOperationsAndUnblockDocument(document)
                documentManager.commitDocument(document)
                document.insertString(replaced.getTextRange.getEndOffset - 1, ", ")
                editor.getCaretModel.moveToOffset(replaced.getTextRange.getEndOffset + 1)
              }
            }
            Some(doIt)
          case _ => None
        }
      case _ => None
    }
  }
}
