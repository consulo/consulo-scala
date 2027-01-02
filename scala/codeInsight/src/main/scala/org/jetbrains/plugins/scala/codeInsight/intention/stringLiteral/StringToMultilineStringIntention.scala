package org.jetbrains.plugins.scala
package codeInsight
package intention
package stringLiteral

import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.Language
import consulo.language.editor.intention.ElementIntentionTool
import consulo.language.editor.intention.IntentionContext
import consulo.language.editor.intention.IntentionExample
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.localize.LocalizeValue
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import consulo.annotation.component.ExtensionImpl

import consulo.language.editor.intention.preview.IntentionPreviewUtils
import consulo.language.editor.util.LanguageUndoUtil
import consulo.codeEditor.Editor
import consulo.language.psi.PsiElement
import org.apache.commons.lang3.StringUtils
import org.jetbrains.plugins.scala.extensions.PsiElementExt
import org.jetbrains.plugins.scala.format._
import org.jetbrains.plugins.scala.lang.psi.api.base.ScInterpolatedStringLiteral
import org.jetbrains.plugins.scala.lang.psi.api.base.literals.ScStringLiteral
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createExpressionFromText
import org.jetbrains.plugins.scala.project.{ProjectContext, ProjectPsiElementExt}
import org.jetbrains.plugins.scala.util.MultilineStringUtil

@ExtensionImpl
final class StringToMultilineStringIntention extends ElementIntentionTool {
  import StringToMultilineStringIntention._

  override def getId: String = "scala.StringToMultilineStringIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupStrings())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.stringToMultilineStringDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.stringToMultilineStringBefore(), ScalaIntentionLocalize.stringToMultilineStringAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.regular.multi.line.string.conversion"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue = {
    stringLiteralParent(element) match {
      case Some(lit) if lit.isMultiLineString => LocalizeValue.of(ScalaCodeInsightBundle.message("convert.to.normal.string"))
      case Some(lit) if lit.hasValidClosingQuotes => LocalizeValue.of(ScalaCodeInsightBundle.message("convert.to.multiline.string"))
      case _ => null
    }
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val editor = context.editor
    if (!element.isValid)
      return

    val lit = stringLiteralParent(element) match {
      case Some(literal) => literal
      case None => return
    }

    if (!IntentionPreviewUtils.prepareElementForWrite(element))
      return
    val containingFile = element.getContainingFile

    if (lit.isMultiLineString) multilineToRegular(lit, editor)
    else regularToMultiline(lit, editor)

    LanguageUndoUtil.markPsiFileForUndo(containingFile)
  }
}

object StringToMultilineStringIntention {
  private val Quote = "\""

  import MultilineStringUtil.{MultilineQuotes => Quotes}

  private def stringLiteralParent(element: PsiElement): Option[ScStringLiteral] =
    element.parentOfType(classOf[ScStringLiteral], strict = false)

  private def regularToMultiline(literal: ScStringLiteral, editor: Editor): Unit = {
    import literal.projectContext

    val document = editor.getDocument
    val documentText = document.getImmutableCharSequence

    val literalRange = literal.getTextRange
    val caretModel = editor.getCaretModel
    val caretOffset = caretModel.getOffset

    // todo (minor) it doesn't restore caret pos for all tests from StringToMultilineStringIntentionTest, especially with escape sequences
    def fixCaretPosition(newOffset: Int): Unit = {
      if (literalRange.contains(caretOffset)) {
        IntentionPreviewUtils.write(() => caretModel.moveToOffset(newOffset))
      }
    }

    def addMargins(
      literalReplaced: ScStringLiteral,
      interpolatorLength: Int,
    ): Unit = {
      if (!literalReplaced.isMultiLineString)
        return

      val caretShiftFromQuoteStart = caretOffset - literalRange.getStartOffset - interpolatorLength
      if (caretShiftFromQuoteStart > 0) {
        val textBeforeCaret = documentText.subSequence(literalRange.getStartOffset, caretOffset)
        val newLinesBeforeCaret = StringUtils.countMatches(textBeforeCaret, "\\n")
        // +2 extra quotes
        // each new line sequence ("\\n") is replaced with a single new line char ('\n') after converting to multiline
        fixCaretPosition(caretOffset + 2 - newLinesBeforeCaret)
      }

      val caretShift = MultilineStringUtil.addMarginsAndFormatMLString(literalReplaced, document, caretModel.getOffset)
      if (caretShift > 0) {
        val newCaretOffset = caretModel.getOffset + caretShift
        fixCaretPosition(newCaretOffset)
      }
    }

    val parts = ScStringLiteralParser.parse(literal, checkStripMargin = true).getOrElse(Nil)
    val prefix = interpolatorPrefix(literal)
    val content = InterpolatedStringFormatter.formatContent(
      parts,
      prefix,
      toMultiline = true,
      noUnicodeEscapesInRawStrings = literal.noUnicodeEscapesInRawStrings
    )
    val newLiteralText = s"$prefix$Quotes$content$Quotes"
    val newLiteral = createExpressionFromText(newLiteralText, literal)
    val replaced = literal.replace(newLiteral).asInstanceOf[ScStringLiteral]
    addMargins(replaced, interpolatorLength = prefix.length)
  }

  private def multilineToRegular(literal: ScStringLiteral, editor: Editor): Unit = {
    implicit val projectContext: ProjectContext = literal.projectContext

    val document = editor.getDocument
    val documentText = document.getImmutableCharSequence

    val literalRange = literal.getTextRange
    val caretModel = editor.getCaretModel
    val caretOffset = caretModel.getOffset

    // todo (minor) it doesn't restore caret pos for all tests from StringToMultilineStringIntentionTest, especially with escape sequences
    def fixCaretPosition(interpolatorLength: Int): Unit = {
      val caretShiftFromQuotesStart = caretOffset - literalRange.getStartOffset - interpolatorLength
      if (literalRange.contains(caretOffset) && caretShiftFromQuotesStart > 0) {
        val textBeforeCaret = documentText.subSequence(literalRange.getStartOffset + 1, caretOffset).toString

        // each new line character ('\n') of multiline string is replaced with a new line sequence ("\\n")
        // after converting to regular string
        val shiftNewLines = textBeforeCaret.count(_ == '\n')
        val shiftQuotes = (-2).min(caretShiftFromQuotesStart)
        val shiftStrippedMargins: Int = literal match {
          case WithStrippedMargin(_, marginChar) =>
            val allMarginsLength = textBeforeCaret.length - textBeforeCaret.stripMargin(marginChar).length
            // fix case when caret is placed inside margin itself
            val spacesInsideMargin = spacesBeforeCaretInsideMargin(textBeforeCaret)
            -allMarginsLength - spacesInsideMargin
          case _ => 0
        }

        val caretShift = shiftNewLines + shiftQuotes + shiftStrippedMargins
        IntentionPreviewUtils.write { () =>
          caretModel.moveToOffset(caretOffset + caretShift)
        }
      }
    }

    val (elementToReplace, parts: Seq[StringPart]) = literal match {
      case WithStrippedMargin(literalWithMarginCall, _) =>
        (literalWithMarginCall, StripMarginParser.parse(literal).getOrElse(Nil))
      case _                                            =>
        (literal, ScStringLiteralParser.parse(literal, checkStripMargin = false).getOrElse(Nil))
    }
    // If we convert multiline `raw` interpolated string with new lines, we need to somehow encode the new lines
    // `raw` string do not support usual escape sequences, so there are 3 options:
    // 1. convert to raw"" and use unicode escape sequence `\u000A` (`\n`)
    // 2. convert to raw"" and use injection of new line ${'\n'}
    // 3. convert to s"" and escape all backslashes
    // Here we stick to 3. approach
    val prefix = interpolatorPrefix(literal) match {
      case "raw" if parts.exists(hasNewLine) => "s"
      case p => p
    }
    val content = InterpolatedStringFormatter.formatContent(
      parts,
      prefix,
      toMultiline = false,
      noUnicodeEscapesInRawStrings = literal.noUnicodeEscapesInRawStrings
    )
    val newLiteralText = s"$prefix$Quote$content$Quote"
    val newLiteral = createExpressionFromText(newLiteralText, literal)
    elementToReplace.replace(newLiteral)
    fixCaretPosition(prefix.length)
  }

  private def hasNewLine(part: StringPart): Boolean =
    part match {
      case Text(t) => t.contains('\n')
      case _ => false
    }

  private def interpolatorPrefix(literal: ScStringLiteral): String =
    literal match {
      case literal: ScInterpolatedStringLiteral =>  literal.referenceName
      case _ => ""
    }

  /* Example 1:
   *  """one
   *    |two
   *    <caret>|three""".stripMargin -> 5 (4 spaces + 1 new line)
   *
   * Example 2:
   *   """one
   *     |two
   *     |th<caret>ree""".stripMargin -> 0 (caret not inside margin)
   */
  private def spacesBeforeCaretInsideMargin(textBeforeCaret: String): Int = {
    var idx = textBeforeCaret.length - 1
    var spaces = 0
    while (idx > 0) {
      textBeforeCaret.charAt(idx) match {
        case ' ' | '\t' => spaces += 1
        case '\n' => return spaces
        case _ => return 0
      }
      idx -= 1
    }
    0
  }
}
