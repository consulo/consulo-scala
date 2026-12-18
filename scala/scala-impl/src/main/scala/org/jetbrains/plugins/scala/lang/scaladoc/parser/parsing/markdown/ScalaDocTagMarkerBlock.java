package org.jetbrains.plugins.scala.lang.scaladoc.parser.parsing.markdown;

import consulo.language.ast.IElementType;
import org.intellij.markdown.MarkdownElementType;
import org.intellij.markdown.parser.LookaheadText;
import org.intellij.markdown.parser.ProductionHolder;
import org.intellij.markdown.parser.constraints.MarkdownConstraints;
import org.intellij.markdown.parser.markerblocks.MarkerBlockImpl;

public class ScalaDocTagMarkerBlock extends MarkerBlockImpl {
    public static final MarkdownElementType TAG_BLOCK = new MarkdownElementType("TAG_BLOCK", false);
    public static final MarkdownElementType TAG_NAME = new MarkdownElementType("TAG_NAME", true);
    public static final MarkdownElementType TAG_ARGUMENT = new MarkdownElementType("TAG_ARGUMENT", false);

    public ScalaDocTagMarkerBlock(MarkdownConstraints constraints, ProductionHolder.Marker marker) {
        super(constraints, marker);
    }

    @Override
    protected int calcNextInterestingOffset(LookaheadText.Position position) {
        // We're interested in the next line to check for tags
        return position.getNextLineOrEofOffset();
    }

    @Override
    protected ClosingAction getDefaultAction() {
        return ClosingAction.DONE;
    }

    @Override
    protected ProcessingResult doProcessToken(LookaheadText.Position position, MarkdownConstraints markdownConstraints) {
        // Tags are the first thing on the line
        if (position.getOffsetInCurrentLine() != -1) {
            return ProcessingResult.PASS;
        }

        CharSequence currentLine = position.getCurrentLine();

        // Tags accept any amount of whitespace at the start of the line
        int start = 0;
        while (start < currentLine.length() && Character.isWhitespace(currentLine.charAt(start))) {
            start++;
        }

        if (start < currentLine.length() && currentLine.charAt(start) == '@') {
            // There's another tag here; close
            return ProcessingResult.DEFAULT;
        } else {
            return ProcessingResult.PASS;
        }
    }

    @Override
    public IElementType getDefaultNodeType() {
        return TAG_BLOCK;
    }

    /**
     * Rechecks tag boundaries at the newline before each line, even if a nested block skipped the scheduled offset.
     * <p>
     * {@link LookaheadText.Position#getOffsetInCurrentLine()} returns {@code -1} on the newline before
     * {@link LookaheadText.Position#getCurrentLine()}, or a zero-based character index within that line.
     * For {@code "code\n  @see Example"}, the offset is {@code -1} at {@code '\n'}, {@code 0} at the first
     * space of {@code "  @see Example"}, and {@code 2} at {@code '@'}.
     */
    @Override
    public boolean isInterestingOffset(LookaheadText.Position position) {
        int offsetInCurrentLine = position.getOffsetInCurrentLine();
        return offsetInCurrentLine == -1;
    }

    @Override
    public boolean allowsSubBlocks() {
        return true;
    }
}
