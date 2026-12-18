package org.jetbrains.plugins.scala.lang.scaladoc.parser.parsing.markdown

import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.parser.constraints.MarkdownConstraints
import org.intellij.markdown.parser.markerblocks.impl.CodeFenceMarkerBlock
import org.intellij.markdown.parser.markerblocks.providers.CodeFenceProvider
import org.intellij.markdown.parser.markerblocks.{MarkerBlock, MarkerBlockProvider}
import org.intellij.markdown.parser.sequentialparsers.SequentialParser
import org.intellij.markdown.parser.{LookaheadText, MarkerProcessor, ProductionHolder}

import java.util
import java.util.regex.Pattern

/**
 * Provides Markdown backtick/tilde fences and legacy ScalaDoc brace fences.
 *
 * Extends [[CodeFenceProvider]] to preserve standard Markdown opening and language parsing
 * while allowing arbitrary indentation before backtick closing fences.
 */
class ScalaDocCodeFenceProvider extends CodeFenceProvider {
  override def createMarkerBlocks(position: LookaheadText#Position, productionHolder: ProductionHolder, t: MarkerProcessor.StateInfo): util.List[MarkerBlock] = {
    val constraints = t.getCurrentConstraints
    // Code blocks should only start at the start of a line in Markdown mode, according to ScalaDoc-the-tool.
    fenceEnd(position, constraints, "{{{") match {
      case Some(end) =>
        productionHolder.addProduction(util.List.of(new SequentialParser.Node(
          position.getOffset, position.getOffset + end,
          MarkdownTokenTypes.CODE_FENCE_START
        )))
        // Unlike Markdown fences, a ScalaDoc closing fence can have arbitrary indentation (e.g. under @note).
        util.List.of(new ScalaDocCodeFenceMarkerBlock(constraints, productionHolder, "[ \\t]*\\}\\}\\}"))
      case None =>
        obtainFenceOpeningInfo(position, constraints) match {
          case null => util.List.of()
          case opening =>
            addFenceStartNodes(position, opening.getInfo, productionHolder)
            val delimiter = opening.getDelimiter
            val block =
              // ScalaDoc allows arbitrary indentation before a backtick closing fence, e.g. aligned with an @example body.
              if (delimiter.startsWith("`")) new ScalaDocCodeFenceMarkerBlock(constraints, productionHolder, "[ \\t]*" + Pattern.quote(delimiter))
              else new CodeFenceMarkerBlock(constraints, productionHolder, delimiter)
            util.List.of(block)
        }
    }
  }

  private def addFenceStartNodes(position: LookaheadText#Position, info: String, productionHolder: ProductionHolder): Unit = {
    val infoStart = position.getNextLineOrEofOffset - info.length
    productionHolder.addProduction(util.List.of(new SequentialParser.Node(position.getOffset, infoStart, MarkdownTokenTypes.CODE_FENCE_START)))
    if (!info.isEmpty)
      productionHolder.addProduction(util.List.of(new SequentialParser.Node(infoStart, position.getNextLineOrEofOffset, MarkdownTokenTypes.FENCE_LANG)))
  }

  override def interruptsParagraph(position: LookaheadText#Position, markdownConstraints: MarkdownConstraints): Boolean =
    fenceEnd(position, markdownConstraints, "{{{").isDefined || super.interruptsParagraph(position, markdownConstraints)

  private def fenceEnd(position: LookaheadText#Position, constraints: MarkdownConstraints, fence: String): Option[Int] = {
    if (
      !MarkerBlockProvider.isStartOfLineWithConstraints(position, constraints)
    )
      None
    else {
      val sequence = position.getCurrentLineFromPosition
      val start = MarkerBlockProvider.passSmallIndent(sequence, 0)
      val trimmed = sequence.subSequence(start, sequence.length())

      if (trimmed.length() >= fence.length &&
        trimmed.subSequence(0, fence.length).toString == fence)
        Some(start + 3)
      else None
    }
  }
}
