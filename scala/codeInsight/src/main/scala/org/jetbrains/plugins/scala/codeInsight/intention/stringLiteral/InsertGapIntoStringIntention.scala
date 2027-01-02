package org.jetbrains.plugins.scala.codeInsight.intention.stringLiteral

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

import consulo.language.editor.intention.preview.IntentionPreviewUtils
import consulo.codeEditor.Editor
import consulo.application.dumb.DumbAware
import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes.{tMULTILINE_STRING, tSTRING}
import org.jetbrains.plugins.scala.lang.psi.api.base.literals.ScStringLiteral

@ExtensionImpl
final class InsertGapIntoStringIntention extends ElementIntentionTool with DumbAware {
  import InsertGapIntoStringIntention._

  override def getId: String = "scala.InsertGapIntoStringIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupStrings())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.insertGapIntoStringDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.insertGapIntoStringBefore(), ScalaIntentionLocalize.insertGapIntoStringAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.insert.gap"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) LocalizeValue.of(ScalaCodeInsightBundle.message("insert.gap.with.concatenation")) else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean = {
    val replacement = getReplacement(editor, element)
    replacement.isDefined
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val editor = context.editor
    val replacement = getReplacement(editor, element)
    replacement.foreach {
      case (text, caretMove) => IntentionPreviewUtils.write { () =>
        val caretModel = editor.getCaretModel
        editor.getDocument.insertString(caretModel.getOffset, text)
        caretModel.moveCaretRelatively(caretMove, 0, false, false, false)
      }
    }
  }
}

object InsertGapIntoStringIntention {

  private def getReplacement(editor: Editor, element: PsiElement): Option[(String, Int)] = {
    //it's cheaper to first just check the node element type before doing any other checks
    val replacementAndShift = element.getNode.getElementType match {
      case `tSTRING`           => Some("\" +  + \"", 4)
      case `tMULTILINE_STRING` => Some("\"\"\" +  + \"\"\"", 6)
      case _                   => None
    }

    def isCaretInsideStringContent: Boolean =
      element.getParent match {
        case stringLiteral: ScStringLiteral =>
          //don't show intention when caret is not inside string content
          stringLiteral.contentRange.containsOffset(editor.getCaretModel.getOffset)
        case _ => false
      }

    replacementAndShift.filter(_ => isCaretInsideStringContent)
  }
}
