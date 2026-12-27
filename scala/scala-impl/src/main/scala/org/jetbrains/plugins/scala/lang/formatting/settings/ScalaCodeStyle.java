/*
 * Copyright 2013-2026 consulo.io
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.jetbrains.plugins.scala.lang.formatting.settings;

import consulo.language.codeStyle.CodeStyleSettings;
import consulo.language.codeStyle.ForceBraces;
import consulo.language.codeStyle.property.CodeStyleChoice;
import consulo.language.codeStyle.property.CodeStyleChoices;
import consulo.language.codeStyle.property.CodeStylePageType;
import consulo.language.codeStyle.property.CodeStyleProperty;
import consulo.language.codeStyle.property.CodeStylePropertyGroup;
import consulo.language.codeStyle.property.CodeStyleValues;
import consulo.language.codeStyle.property.StandardCodeStyle;
import consulo.scala.localize.ScalaCodeStyleLocalize;
import org.jdom.Element;
import org.jetbrains.plugins.scala.api.ScalaLanguage;

import java.util.ArrayList;
import java.util.List;

/**
 * The options of Scala, see {@link ScalaCodeStyleSettings} for the way the formatter reads them.
 *
 * @author VISTALL
 * @since 2026-12-27
 */
public final class ScalaCodeStyle {
    public enum TrailingCommaMode {
        TRAILING_COMMA_KEEP,
        TRAILING_COMMA_REMOVE_WHEN_MULTILINE,
        TRAILING_COMMA_ADD_WHEN_MULTILINE
    }

    public static final int INTELLIJ_FORMATTER = 0;
    public static final int SCALAFMT_FORMATTER = 1;

    public static final int DO_NOT_ALIGN = 0;
    public static final int ON_FIRST_TOKEN = 1;
    public static final int ON_FIRST_ANCESTOR = 2;
    public static final int ALIGN_TO_EXTENDS = 3;

    public static final int ALIGN_ON_COLON = 1;
    public static final int ALIGN_ON_TYPE = 2;

    public static final int NO_NEW_LINE = 0;
    public static final int NEW_LINE_ALWAYS = 1;
    public static final int NEW_LINE_FOR_MULTIPLE_ARGUMENTS = 2;

    public static final String EXCLUDE_PREFIX = "exclude:";

    // the special entries of the import layout as they are saved
    public static final String BLANK_LINE = "_______ blank line _______";
    public static final String BASE_PACKAGE_IMPORTS = "base package imports";
    public static final String ALL_OTHER_IMPORTS = "all other imports";

    public static final String DEFAULT_IMPLICIT_VALUE_CLASS_SUFFIX = "Ops";

    private static final int MAX_COUNT = 999;
    private static final int MAX_BLANK_LINES = 10;
    private static final int MAX_INDENT = 32;

    public static final CodeStylePropertyGroup GROUP = CodeStylePropertyGroup.create("ScalaCodeStyleSettings");

    public static final CodeStylePageType FORMATTER_PAGE =
        new CodeStylePageType("scala.formatter", ScalaCodeStyleLocalize.pageFormatter());
    public static final CodeStylePageType SCALADOC_PAGE =
        new CodeStylePageType("scala.scaladoc", ScalaCodeStyleLocalize.pageScaladoc());
    public static final CodeStylePageType IMPORTS_PAGE =
        new CodeStylePageType("scala.imports", ScalaCodeStyleLocalize.pageImports());
    public static final CodeStylePageType MULTILINE_STRINGS_PAGE =
        new CodeStylePageType("scala.multilineStrings", ScalaCodeStyleLocalize.pageMultilineStrings());
    public static final CodeStylePageType TYPE_ANNOTATIONS_PAGE =
        new CodeStylePageType("scala.typeAnnotations", ScalaCodeStyleLocalize.pageTypeAnnotations());
    public static final CodeStylePageType OTHER_PAGE =
        new CodeStylePageType("scala.other", ScalaCodeStyleLocalize.pageOther());

    private static final List<CodeStyleChoice<Integer>> FORMATTERS = List.of(
        new CodeStyleChoice<>(INTELLIJ_FORMATTER, "built_in", ScalaCodeStyleLocalize.formatterBuiltIn(), List.of("0")),
        new CodeStyleChoice<>(SCALAFMT_FORMATTER, "scalafmt", ScalaCodeStyleLocalize.formatterScalafmt(), List.of("1"))
    );

    private static final List<CodeStyleChoice<Integer>> EXTENDS_ALIGNMENTS = List.of(
        new CodeStyleChoice<>(DO_NOT_ALIGN, "do_not_align", ScalaCodeStyleLocalize.extendsAlignNone(), List.of("0")),
        new CodeStyleChoice<>(ON_FIRST_TOKEN, "on_first_token", ScalaCodeStyleLocalize.extendsAlignFirstToken(), List.of("1")),
        new CodeStyleChoice<>(ALIGN_TO_EXTENDS, "align_to_extends", ScalaCodeStyleLocalize.extendsAlignToExtends(), List.of("3"))
    );

    private static final List<CodeStyleChoice<Integer>> TYPE_ALIGNMENTS = List.of(
        new CodeStyleChoice<>(DO_NOT_ALIGN, "do_not_align", ScalaCodeStyleLocalize.typeAlignNone(), List.of("0")),
        new CodeStyleChoice<>(ALIGN_ON_COLON, "on_colon", ScalaCodeStyleLocalize.typeAlignOnColon(), List.of("1")),
        new CodeStyleChoice<>(ALIGN_ON_TYPE, "on_type", ScalaCodeStyleLocalize.typeAlignOnType(), List.of("2"))
    );

    private static final List<CodeStyleChoice<Integer>> NEW_LINES_AFTER_LPAREN = List.of(
        new CodeStyleChoice<>(NO_NEW_LINE, "no_new_line", ScalaCodeStyleLocalize.newLineNone(), List.of("0")),
        new CodeStyleChoice<>(NEW_LINE_ALWAYS, "new_line_always", ScalaCodeStyleLocalize.newLineAlways(), List.of("1")),
        new CodeStyleChoice<>(
            NEW_LINE_FOR_MULTIPLE_ARGUMENTS,
            "new_line_for_multiple_arguments",
            ScalaCodeStyleLocalize.newLineForMultipleArguments(),
            List.of("2")
        )
    );

    private static final List<CodeStyleChoice<Boolean>> IMPORT_SYNTAXES = List.of(
        new CodeStyleChoice<>(false, "false", ScalaCodeStyleLocalize.importSyntaxScala3()),
        new CodeStyleChoice<>(true, "true", ScalaCodeStyleLocalize.importSyntaxScala2())
    );

    private static final List<CodeStyleChoice<TrailingCommaMode>> TRAILING_COMMAS = List.of(
        new CodeStyleChoice<>(
            TrailingCommaMode.TRAILING_COMMA_KEEP,
            "trailing_comma_keep",
            ScalaCodeStyleLocalize.trailingCommaKeep(),
            List.of("TRAILING_COMMA_KEEP")
        ),
        new CodeStyleChoice<>(
            TrailingCommaMode.TRAILING_COMMA_REMOVE_WHEN_MULTILINE,
            "trailing_comma_remove_when_multiline",
            ScalaCodeStyleLocalize.trailingCommaRemove(),
            List.of("TRAILING_COMMA_REMOVE_WHEN_MULTILINE")
        ),
        new CodeStyleChoice<>(
            TrailingCommaMode.TRAILING_COMMA_ADD_WHEN_MULTILINE,
            "trailing_comma_add_when_multiline",
            ScalaCodeStyleLocalize.trailingCommaAdd(),
            List.of("TRAILING_COMMA_ADD_WHEN_MULTILINE")
        )
    );

    private static final List<String> DEFAULT_IMPORTS_WITH_PREFIX = List.of(
        "exclude:scala.collection.mutable.ArrayBuffer",
        "exclude:scala.collection.mutable.ListBuffer",
        "exclude:scala.collection.mutable.StringBuilder",
        "java.lang.StringBuilder",
        "java.util.AbstractCollection",
        "java.util.AbstractList",
        "java.util.AbstractMap",
        "java.util.AbstractQueue",
        "java.util.AbstractSequentialList",
        "java.util.AbstractSet",
        "java.util.ArrayDeque",
        "java.util.ArrayList",
        "java.util.Arrays",
        "java.util.BitSet",
        "java.util.Collection",
        "java.util.Deque",
        "java.util.EnumMap",
        "java.util.EnumSet",
        "java.util.Enumeration",
        "java.util.HashMap",
        "java.util.HashSet",
        "java.util.Hashtable",
        "java.util.IdentityHashMap",
        "java.util.Iterator",
        "java.util.LinkedHashMap",
        "java.util.LinkedHashSet",
        "java.util.LinkedList",
        "java.util.List",
        "java.util.ListIterator",
        "java.util.Map",
        "java.util.NavigableMap",
        "java.util.NavigableSet",
        "java.util.Queue",
        "java.util.Set",
        "java.util.SortedMap",
        "java.util.SortedSet",
        "java.util.Stack",
        "java.util.SubList",
        "java.util.TreeMap",
        "java.util.TreeSet",
        "java.util.Vector",
        "java.util.WeakHashMap",
        "org.scalatest.fixture._",
        "org.scalatest.path._",
        "scala.collection.mutable._",
        "scala.reflect.macros.blackbox.Context",
        "scala.reflect.macros.whitebox.Context"
    );

    private static final List<String> DEFAULT_IMPORT_LAYOUT = List.of(
        BASE_PACKAGE_IMPORTS,
        BLANK_LINE,
        ALL_OTHER_IMPORTS,
        BLANK_LINE,
        "java",
        "javax",
        "scala"
    );

    public static final CodeStyleProperty<Integer> FORMATTER = GROUP.choice("FORMATTER", FORMATTERS)
        .title(ScalaCodeStyleLocalize.optionFormatter())
        .build();

    public static final CodeStyleProperty<String> SCALAFMT_CONFIG_PATH = GROUP.string("SCALAFMT_CONFIG_PATH")
        .title(ScalaCodeStyleLocalize.optionScalafmtConfigPath())
        .build();

    public static final CodeStyleProperty<Boolean> SCALAFMT_SHOW_INVALID_CODE_WARNINGS = GROUP.bool("SCALAFMT_SHOW_INVALID_CODE_WARNINGS")
        .title(ScalaCodeStyleLocalize.optionScalafmtShowInvalidCodeWarnings())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> SCALAFMT_USE_INTELLIJ_FORMATTER_FOR_RANGE_FORMAT =
        GROUP.bool("SCALAFMT_USE_INTELLIJ_FORMATTER_FOR_RANGE_FORMAT")
            .title(ScalaCodeStyleLocalize.optionScalafmtUseIntellijFormatterForRangeFormat())
            .defaultValue(true)
            .build();

    public static final CodeStyleProperty<Boolean> SCALAFMT_REFORMAT_ON_FILES_SAVE = GROUP.bool("SCALAFMT_REFORMAT_ON_FILES_SAVE")
        .title(ScalaCodeStyleLocalize.optionScalafmtReformatOnFilesSave())
        .build();

    public static final CodeStyleProperty<Boolean> SCALAFMT_FALLBACK_TO_DEFAULT_SETTINGS =
        GROUP.bool("SCALAFMT_FALLBACK_TO_DEFAULT_SETTINGS")
            .title(ScalaCodeStyleLocalize.optionScalafmtFallbackToDefaultSettings())
            .build();

    public static final CodeStyleProperty<Boolean> WRAP_BEFORE_WITH_KEYWORD = GROUP.bool("WRAP_BEFORE_WITH_KEYWORD")
        .title(ScalaCodeStyleLocalize.optionWrapBeforeWithKeyword())
        .section(StandardCodeStyle.EXTENDS_LIST_WRAP.getSection())
        .build();

    public static final CodeStyleProperty<Integer> ALIGN_EXTENDS_WITH = GROUP.choice("ALIGN_EXTENDS_WITH", EXTENDS_ALIGNMENTS)
        .title(ScalaCodeStyleLocalize.optionAlignExtendsWith())
        .section(StandardCodeStyle.EXTENDS_LIST_WRAP.getSection())
        .build();

    public static final CodeStyleProperty<ForceBraces> METHOD_BRACE_FORCE =
        GROUP.choice("METHOD_BRACE_FORCE", CodeStyleChoices.FORCE_BRACES)
            .title(ScalaCodeStyleLocalize.optionMethodBraceForce())
            .section(ScalaCodeStyleLocalize.sectionMethodDefinition())
            .build();

    public static final CodeStyleProperty<ForceBraces> TRY_BRACE_FORCE = GROUP.choice("TRY_BRACE_FORCE", CodeStyleChoices.FORCE_BRACES)
        .title(ScalaCodeStyleLocalize.optionTryBraceForce())
        .section(StandardCodeStyle.CATCH_ON_NEW_LINE.getSection())
        .build();

    public static final CodeStyleProperty<ForceBraces> FINALLY_BRACE_FORCE =
        GROUP.choice("FINALLY_BRACE_FORCE", CodeStyleChoices.FORCE_BRACES)
            .title(ScalaCodeStyleLocalize.optionFinallyBraceForce())
            .section(StandardCodeStyle.CATCH_ON_NEW_LINE.getSection())
            .build();

    public static final CodeStyleProperty<ForceBraces> CLOSURE_BRACE_FORCE =
        GROUP.choice("CLOSURE_BRACE_FORCE", CodeStyleChoices.FORCE_BRACES)
            .title(ScalaCodeStyleLocalize.optionClosureBraceForce())
            .section(ScalaCodeStyleLocalize.sectionAnonymousMethodDefinition())
            .build();

    public static final CodeStyleProperty<ForceBraces> CASE_CLAUSE_BRACE_FORCE =
        GROUP.choice("CASE_CLAUSE_BRACE_FORCE", CodeStyleChoices.FORCE_BRACES)
            .title(ScalaCodeStyleLocalize.optionCaseClauseBraceForce())
            .section(ScalaCodeStyleLocalize.sectionMatchStatement())
            .build();

    public static final CodeStyleProperty<Boolean> PLACE_CLOSURE_PARAMETERS_ON_NEW_LINE = GROUP.bool("PLACE_CLOSURE_PARAMETERS_ON_NEW_LINE")
        .title(ScalaCodeStyleLocalize.optionPlaceClosureParametersOnNewLine())
        .section(ScalaCodeStyleLocalize.sectionAnonymousMethodDefinition())
        .build();

    public static final CodeStyleProperty<Boolean> PLACE_SELF_TYPE_ON_NEW_LINE = GROUP.bool("PLACE_SELF_TYPE_ON_NEW_LINE")
        .title(ScalaCodeStyleLocalize.optionPlaceSelfTypeOnNewLine())
        .section(ScalaCodeStyleLocalize.sectionClassDefinition())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> ALIGN_IF_ELSE = GROUP.bool("ALIGN_IF_ELSE")
        .title(ScalaCodeStyleLocalize.optionAlignIfElse())
        .section(StandardCodeStyle.IF_BRACE_FORCE.getSection())
        .build();

    public static final CodeStyleProperty<Boolean> NOT_CONTINUATION_INDENT_FOR_PARAMS = GROUP.bool("NOT_CONTINUATION_INDENT_FOR_PARAMS")
        .title(ScalaCodeStyleLocalize.optionNotContinuationIndentForParams())
        .section(StandardCodeStyle.METHOD_PARAMETERS_WRAP.getSection())
        .build();

    public static final CodeStyleProperty<Integer> ALIGN_PARAMETER_TYPES_IN_MULTILINE_DECLARATIONS =
        GROUP.choice("ALIGN_PARAMETER_TYPES_IN_MULTILINE_DECLARATIONS", TYPE_ALIGNMENTS)
            .title(ScalaCodeStyleLocalize.optionAlignParameterTypesInMultilineDeclarations())
            .section(StandardCodeStyle.METHOD_PARAMETERS_WRAP.getSection())
            .build();

    public static final CodeStyleProperty<Boolean> INDENT_FIRST_PARAMETER = GROUP.bool("INDENT_FIRST_PARAMETER")
        .title(ScalaCodeStyleLocalize.optionIndentFirstParameter())
        .section(StandardCodeStyle.METHOD_PARAMETERS_WRAP.getSection())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> INDENT_FIRST_PARAMETER_CLAUSE = GROUP.bool("INDENT_FIRST_PARAMETER_CLAUSE")
        .title(ScalaCodeStyleLocalize.optionIndentFirstParameterClause())
        .section(StandardCodeStyle.METHOD_PARAMETERS_WRAP.getSection())
        .build();

    public static final CodeStyleProperty<Boolean> ALIGN_IN_COLUMNS_CASE_BRANCH = GROUP.bool("ALIGN_IN_COLUMNS_CASE_BRANCH")
        .title(ScalaCodeStyleLocalize.optionAlignInColumnsCaseBranch())
        .section(ScalaCodeStyleLocalize.sectionMatchStatement())
        .build();

    public static final CodeStyleProperty<Boolean> ALIGN_COMPOSITE_PATTERN = GROUP.bool("ALIGN_COMPOSITE_PATTERN")
        .title(ScalaCodeStyleLocalize.optionAlignCompositePattern())
        .section(ScalaCodeStyleLocalize.sectionMatchStatement())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> DO_NOT_INDENT_CASE_CLAUSE_BODY = GROUP.bool("DO_NOT_INDENT_CASE_CLAUSE_BODY")
        .title(ScalaCodeStyleLocalize.optionDoNotIndentCaseClauseBody())
        .section(ScalaCodeStyleLocalize.sectionMatchStatement())
        .build();

    public static final CodeStyleProperty<Boolean> DO_NOT_ALIGN_BLOCK_EXPR_PARAMS = GROUP.bool("DO_NOT_ALIGN_BLOCK_EXPR_PARAMS")
        .title(ScalaCodeStyleLocalize.optionDoNotAlignBlockExprParams())
        .section(StandardCodeStyle.CALL_PARAMETERS_WRAP.getSection())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> INDENT_BRACED_FUNCTION_ARGS = GROUP.bool("INDENT_BRACED_FUNCTION_ARGS")
        .title(ScalaCodeStyleLocalize.optionIndentBracedFunctionArgs())
        .section(StandardCodeStyle.CALL_PARAMETERS_WRAP.getSection())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Integer> CALL_PARAMETERS_NEW_LINE_AFTER_LPAREN =
        GROUP.choice("CALL_PARAMETERS_NEW_LINE_AFTER_LPAREN", NEW_LINES_AFTER_LPAREN)
            .title(ScalaCodeStyleLocalize.optionCallParametersNewLineAfterLparen())
            .section(StandardCodeStyle.CALL_PARAMETERS_WRAP.getSection())
            .build();

    public static final CodeStyleProperty<Boolean> DO_NOT_INDENT_TUPLES_CLOSE_BRACE = GROUP.bool("DO_NOT_INDENT_TUPLES_CLOSE_BRACE")
        .title(ScalaCodeStyleLocalize.optionDoNotIndentTuplesCloseBrace())
        .section(ScalaCodeStyleLocalize.sectionTuple())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> ALIGN_TUPLE_ELEMENTS = GROUP.bool("ALIGN_TUPLE_ELEMENTS")
        .title(ScalaCodeStyleLocalize.optionAlignTupleElements())
        .section(ScalaCodeStyleLocalize.sectionTuple())
        .build();

    public static final CodeStyleProperty<Boolean> INDENT_YIELD_AFTER_ONE_LINE_ENUMERATORS =
        GROUP.bool("INDENT_YIELD_AFTER_ONE_LINE_ENUMERATORS")
            .title(ScalaCodeStyleLocalize.optionIndentYieldAfterOneLineEnumerators())
            .section(StandardCodeStyle.FOR_STATEMENT_WRAP.getSection())
            .defaultValue(true)
            .build();

    public static final CodeStyleProperty<Boolean> INDENT_TYPE_ARGUMENTS = GROUP.bool("INDENT_TYPE_ARGUMENTS")
        .title(ScalaCodeStyleLocalize.optionIndentTypeArguments())
        .section(ScalaCodeStyleLocalize.sectionTypeArguments())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> INDENT_TYPE_PARAMETERS = GROUP.bool("INDENT_TYPE_PARAMETERS")
        .title(ScalaCodeStyleLocalize.optionIndentTypeParameters())
        .section(ScalaCodeStyleLocalize.sectionTypeParameters())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> INDENT_FEWER_BRACES_IN_METHOD_CALL_CHAINS =
        GROUP.bool("INDENT_FEWER_BRACES_IN_METHOD_CALL_CHAINS")
            .title(ScalaCodeStyleLocalize.optionIndentFewerBracesInMethodCallChains())
            .section(StandardCodeStyle.METHOD_CALL_CHAIN_WRAP.getSection())
            .build();

    public static final CodeStyleProperty<Boolean> KEEP_XML_FORMATTING = GROUP.bool("KEEP_XML_FORMATTING")
        .title(ScalaCodeStyleLocalize.optionKeepXmlFormatting())
        .section(ScalaCodeStyleLocalize.sectionXmlFormatting())
        .build();

    public static final CodeStyleProperty<Boolean> KEEP_ONE_LINE_LAMBDAS_IN_ARG_LIST = GROUP.bool("KEEP_ONE_LINE_LAMBDAS_IN_ARG_LIST")
        .title(ScalaCodeStyleLocalize.optionKeepOneLineLambdasInArgList())
        .section(StandardCodeStyle.KEEP_LINE_BREAKS.getSection())
        .build();

    public static final CodeStyleProperty<Boolean> NEW_LINE_AFTER_CASE_CLAUSE_ARROW_WHEN_MULTILINE_BODY =
        GROUP.bool("NEW_LINE_AFTER_CASE_CLAUSE_ARROW_WHEN_MULTILINE_BODY")
            .build();

    public static final CodeStyleProperty<Boolean> SPACE_AFTER_MODIFIERS_CONSTRUCTOR = GROUP.bool("SPACE_AFTER_MODIFIERS_CONSTRUCTOR")
        .title(ScalaCodeStyleLocalize.optionSpaceAfterModifiersConstructor())
        .section(StandardCodeStyle.SPACE_BEFORE_METHOD_PARENTHESES.getSection())
        .build();

    public static final CodeStyleProperty<Boolean> SPACE_BEFORE_INFIX_METHOD_CALL_PARENTHESES =
        GROUP.bool("SPACE_BEFORE_INFIX_METHOD_CALL_PARENTHESES")
            .title(ScalaCodeStyleLocalize.optionSpaceBeforeInfixMethodCallParentheses())
            .section(StandardCodeStyle.SPACE_BEFORE_METHOD_PARENTHESES.getSection())
            .build();

    public static final CodeStyleProperty<Boolean> SPACE_BEFORE_INFIX_OPERATOR_LIKE_METHOD_CALL_PARENTHESES =
        GROUP.bool("SPACE_BEFORE_INFIX_OPERATOR_LIKE_METHOD_CALL_PARENTHESES")
            .title(ScalaCodeStyleLocalize.optionSpaceBeforeInfixOperatorLikeMethodCallParentheses())
            .section(StandardCodeStyle.SPACE_BEFORE_METHOD_PARENTHESES.getSection())
            .defaultValue(true)
            .build();

    public static final CodeStyleProperty<Boolean> SPACE_BEFORE_INFIX_LIKE_METHOD_PARENTHESES =
        GROUP.bool("SPACE_BEFORE_INFIX_LIKE_METHOD_PARENTHESES")
            .title(ScalaCodeStyleLocalize.optionSpaceBeforeInfixLikeMethodParentheses())
            .section(StandardCodeStyle.SPACE_BEFORE_METHOD_PARENTHESES.getSection())
            .build();

    public static final CodeStyleProperty<Boolean> PRESERVE_SPACE_AFTER_METHOD_DECLARATION_NAME =
        GROUP.bool("PRESERVE_SPACE_AFTER_METHOD_DECLARATION_NAME")
            .title(ScalaCodeStyleLocalize.optionPreserveSpaceAfterMethodDeclarationName())
            .section(StandardCodeStyle.SPACE_BEFORE_METHOD_PARENTHESES.getSection())
            .build();

    public static final CodeStyleProperty<Boolean> SPACE_BEFORE_BRACE_METHOD_CALL = GROUP.bool("SPACE_BEFORE_BRACE_METHOD_CALL")
        .title(ScalaCodeStyleLocalize.optionSpaceBeforeBraceMethodCall())
        .section(StandardCodeStyle.SPACE_BEFORE_CLASS_LBRACE.getSection())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> SPACE_AFTER_TYPE_COLON = GROUP.bool("SPACE_AFTER_TYPE_COLON")
        .title(ScalaCodeStyleLocalize.optionSpaceAfterTypeColon())
        .section(StandardCodeStyle.SPACE_AFTER_COMMA.getSection())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> SPACE_BEFORE_TYPE_COLON = GROUP.bool("SPACE_BEFORE_TYPE_COLON")
        .title(ScalaCodeStyleLocalize.optionSpaceBeforeTypeColon())
        .section(StandardCodeStyle.SPACE_AFTER_COMMA.getSection())
        .build();

    public static final CodeStyleProperty<Boolean> SPACE_INSIDE_CLOSURE_BRACES = GROUP.bool("SPACE_INSIDE_CLOSURE_BRACES")
        .title(ScalaCodeStyleLocalize.optionSpaceInsideClosureBraces())
        .section(StandardCodeStyle.SPACE_AFTER_COMMA.getSection())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> SPACES_AROUND_AT_IN_PATTERNS = GROUP.bool("SPACES_AROUND_AT_IN_PATTERNS")
        .title(ScalaCodeStyleLocalize.optionSpacesAroundAtInPatterns())
        .section(StandardCodeStyle.SPACE_AFTER_COMMA.getSection())
        .build();

    public static final CodeStyleProperty<Boolean> NEWLINE_AFTER_ANNOTATIONS = GROUP.bool("NEWLINE_AFTER_ANNOTATIONS")
        .title(ScalaCodeStyleLocalize.optionNewlineAfterAnnotations())
        .section(StandardCodeStyle.SPACE_AFTER_COMMA.getSection())
        .build();

    public static final CodeStyleProperty<Boolean> KEEP_COMMENTS_ON_SAME_LINE = GROUP.bool("KEEP_COMMENTS_ON_SAME_LINE")
        .title(ScalaCodeStyleLocalize.optionKeepCommentsOnSameLine())
        .section(StandardCodeStyle.SPACE_AFTER_COMMA.getSection())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> SPACE_BEFORE_TYPE_PARAMETER_IN_DEF_LIST =
        GROUP.bool("SPACE_BEFORE_TYPE_PARAMETER_IN_DEF_LIST")
            .title(ScalaCodeStyleLocalize.optionSpaceBeforeTypeParameterInDefList())
            .section(StandardCodeStyle.SPACE_BEFORE_TYPE_PARAMETER_LIST.getSection())
            .build();

    public static final CodeStyleProperty<Boolean> SPACE_BEFORE_TYPE_PARAMETER_LEADING_CONTEXT_BOUND_COLON =
        GROUP.bool("SPACE_BEFORE_TYPE_PARAMETER_LEADING_CONTEXT_BOUND_COLON")
            .title(ScalaCodeStyleLocalize.optionSpaceBeforeTypeParameterLeadingContextBoundColon())
            .section(StandardCodeStyle.SPACE_BEFORE_TYPE_PARAMETER_LIST.getSection())
            .build();

    public static final CodeStyleProperty<Boolean> SPACE_BEFORE_TYPE_PARAMETER_LEADING_CONTEXT_BOUND_COLON_HK =
        GROUP.bool("SPACE_BEFORE_TYPE_PARAMETER_LEADING_CONTEXT_BOUND_COLON_HK")
            .title(ScalaCodeStyleLocalize.optionSpaceBeforeTypeParameterLeadingContextBoundColonHk())
            .section(StandardCodeStyle.SPACE_BEFORE_TYPE_PARAMETER_LIST.getSection())
            .defaultValue(true)
            .build();

    public static final CodeStyleProperty<Boolean> SPACE_BEFORE_TYPE_PARAMETER_REST_CONTEXT_BOUND_COLONS =
        GROUP.bool("SPACE_BEFORE_TYPE_PARAMETER_REST_CONTEXT_BOUND_COLONS")
            .title(ScalaCodeStyleLocalize.optionSpaceBeforeTypeParameterRestContextBoundColons())
            .section(StandardCodeStyle.SPACE_BEFORE_TYPE_PARAMETER_LIST.getSection())
            .defaultValue(true)
            .build();

    public static final CodeStyleProperty<Boolean> SPACE_INSIDE_SELF_TYPE_BRACES = GROUP.bool("SPACE_INSIDE_SELF_TYPE_BRACES")
        .title(ScalaCodeStyleLocalize.optionSpaceInsideSelfTypeBraces())
        .section(StandardCodeStyle.SPACE_WITHIN_PARENTHESES.getSection())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> SPACES_IN_IMPORTS = GROUP.bool("SPACES_IN_IMPORTS")
        .title(ScalaCodeStyleLocalize.optionSpacesInImports())
        .section(StandardCodeStyle.SPACE_WITHIN_PARENTHESES.getSection())
        .build();

    public static final CodeStyleProperty<Boolean> SPACES_IN_ONE_LINE_BLOCKS = GROUP.bool("SPACES_IN_ONE_LINE_BLOCKS")
        .title(ScalaCodeStyleLocalize.optionSpacesInOneLineBlocks())
        .section(StandardCodeStyle.SPACE_WITHIN_PARENTHESES.getSection())
        .build();

    public static final CodeStyleProperty<Integer> BLANK_LINES_AROUND_METHOD_IN_INNER_SCOPES =
        GROUP.integer("BLANK_LINES_AROUND_METHOD_IN_INNER_SCOPES", 0, MAX_BLANK_LINES)
            .title(ScalaCodeStyleLocalize.optionBlankLinesAroundMethodInInnerScopes())
            .section(StandardCodeStyle.BLANK_LINES_AROUND_METHOD.getSection())
            .defaultValue(1)
            .build();

    public static final CodeStyleProperty<Integer> BLANK_LINES_AROUND_FIELD_IN_INNER_SCOPES =
        GROUP.integer("BLANK_LINES_AROUND_FIELD_IN_INNER_SCOPES", 0, MAX_BLANK_LINES)
            .title(ScalaCodeStyleLocalize.optionBlankLinesAroundFieldInInnerScopes())
            .section(StandardCodeStyle.BLANK_LINES_AROUND_METHOD.getSection())
            .build();

    public static final CodeStyleProperty<Integer> BLANK_LINES_AROUND_CLASS_IN_INNER_SCOPES =
        GROUP.integer("BLANK_LINES_AROUND_CLASS_IN_INNER_SCOPES", 0, MAX_BLANK_LINES)
            .title(ScalaCodeStyleLocalize.optionBlankLinesAroundClassInInnerScopes())
            .section(StandardCodeStyle.BLANK_LINES_AROUND_METHOD.getSection())
            .build();

    public static final CodeStyleProperty<Boolean> ENABLE_SCALADOC_FORMATTING = GROUP.bool("ENABLE_SCALADOC_FORMATTING")
        .title(ScalaCodeStyleLocalize.optionEnableScaladocFormatting())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> USE_SCALADOC2_FORMATTING = GROUP.bool("USE_SCALADOC2_FORMATTING")
        .title(ScalaCodeStyleLocalize.optionUseScaladoc2Formatting())
        .build();

    public static final CodeStyleProperty<Boolean> SD_ALIGN_PARAMETERS_COMMENTS = GROUP.bool("SD_ALIGN_PARAMETERS_COMMENTS")
        .title(ScalaCodeStyleLocalize.optionSdAlignParametersComments())
        .section(ScalaCodeStyleLocalize.sectionScaladocAlignment())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> SD_ALIGN_EXCEPTION_COMMENTS = GROUP.bool("SD_ALIGN_EXCEPTION_COMMENTS")
        .title(ScalaCodeStyleLocalize.optionSdAlignExceptionComments())
        .section(ScalaCodeStyleLocalize.sectionScaladocAlignment())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> SD_ALIGN_RETURN_COMMENTS = GROUP.bool("SD_ALIGN_RETURN_COMMENTS")
        .title(ScalaCodeStyleLocalize.optionSdAlignReturnComments())
        .section(ScalaCodeStyleLocalize.sectionScaladocAlignment())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> SD_ALIGN_OTHER_TAGS_COMMENTS = GROUP.bool("SD_ALIGN_OTHER_TAGS_COMMENTS")
        .title(ScalaCodeStyleLocalize.optionSdAlignOtherTagsComments())
        .section(ScalaCodeStyleLocalize.sectionScaladocAlignment())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> SD_ALIGN_LIST_ITEM_CONTENT = GROUP.bool("SD_ALIGN_LIST_ITEM_CONTENT")
        .title(ScalaCodeStyleLocalize.optionSdAlignListItemContent())
        .section(ScalaCodeStyleLocalize.sectionScaladocAlignment())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> SD_KEEP_BLANK_LINES_BETWEEN_TAGS = GROUP.bool("SD_KEEP_BLANK_LINES_BETWEEN_TAGS")
        .title(ScalaCodeStyleLocalize.optionSdKeepBlankLinesBetweenTags())
        .section(ScalaCodeStyleLocalize.sectionScaladocBlankLines())
        .build();

    public static final CodeStyleProperty<Boolean> SD_BLANK_LINE_BEFORE_TAGS = GROUP.bool("SD_BLANK_LINE_BEFORE_TAGS")
        .title(ScalaCodeStyleLocalize.optionSdBlankLineBeforeTags())
        .section(ScalaCodeStyleLocalize.sectionScaladocBlankLines())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> SD_BLANK_LINE_AFTER_PARAMETERS_COMMENTS =
        GROUP.bool("SD_BLANK_LINE_AFTER_PARAMETERS_COMMENTS")
            .title(ScalaCodeStyleLocalize.optionSdBlankLineAfterParametersComments())
            .section(ScalaCodeStyleLocalize.sectionScaladocBlankLines())
            .build();

    public static final CodeStyleProperty<Boolean> SD_BLANK_LINE_AFTER_RETURN_COMMENTS = GROUP.bool("SD_BLANK_LINE_AFTER_RETURN_COMMENTS")
        .title(ScalaCodeStyleLocalize.optionSdBlankLineAfterReturnComments())
        .section(ScalaCodeStyleLocalize.sectionScaladocBlankLines())
        .build();

    public static final CodeStyleProperty<Boolean> SD_BLANK_LINE_BETWEEN_PARAMETERS = GROUP.bool("SD_BLANK_LINE_BETWEEN_PARAMETERS")
        .title(ScalaCodeStyleLocalize.optionSdBlankLineBetweenParameters())
        .section(ScalaCodeStyleLocalize.sectionScaladocBlankLines())
        .build();

    public static final CodeStyleProperty<Boolean> SD_BLANK_LINE_BEFORE_PARAMETERS = GROUP.bool("SD_BLANK_LINE_BEFORE_PARAMETERS")
        .title(ScalaCodeStyleLocalize.optionSdBlankLineBeforeParameters())
        .section(ScalaCodeStyleLocalize.sectionScaladocBlankLines())
        .build();

    public static final CodeStyleProperty<Boolean> SD_PRESERVE_SPACES_IN_TAGS = GROUP.bool("SD_PRESERVE_SPACES_IN_TAGS")
        .title(ScalaCodeStyleLocalize.optionSdPreserveSpacesInTags())
        .section(ScalaCodeStyleLocalize.sectionScaladocOther())
        .build();

    public static final CodeStyleProperty<Integer> CLASS_COUNT_TO_USE_IMPORT_ON_DEMAND =
        GROUP.integer("CLASS_COUNT_TO_USE_IMPORT_ON_DEMAND", 1, MAX_COUNT)
            .title(ScalaCodeStyleLocalize.optionClassCountToUseImportOnDemand())
            .defaultValue(5)
            .oldName("classCountToUseImportOnDemand")
            .build();

    public static final CodeStyleProperty<Boolean> FORCE_SCALA2_IMPORT_SYNTAX_IN_SOURCE3 =
        GROUP.choice("FORCE_SCALA2_IMPORT_SYNTAX_IN_SOURCE3", IMPORT_SYNTAXES)
            .title(ScalaCodeStyleLocalize.optionForceScala2ImportSyntaxInSource3())
            .oldName("forceScala2ImportSyntaxInSource3")
            .build();

    public static final CodeStyleProperty<Boolean> ADD_IMPORT_MOST_CLOSE_TO_REFERENCE = GROUP.bool("ADD_IMPORT_MOST_CLOSE_TO_REFERENCE")
        .title(ScalaCodeStyleLocalize.optionAddImportMostCloseToReference())
        .oldName("addImportMostCloseToReference")
        .build();

    public static final CodeStyleProperty<Boolean> ADD_FULL_QUALIFIED_IMPORTS = GROUP.bool("ADD_FULL_QUALIFIED_IMPORTS")
        .title(ScalaCodeStyleLocalize.optionAddFullQualifiedImports())
        .defaultValue(true)
        .oldName("addFullQualifiedImports")
        .build();

    public static final CodeStyleProperty<Boolean> ADD_IMPORTS_RELATIVE_TO_BASE_PACKAGE = GROUP.bool("ADD_IMPORTS_RELATIVE_TO_BASE_PACKAGE")
        .title(ScalaCodeStyleLocalize.optionAddImportsRelativeToBasePackage())
        .defaultValue(true)
        .oldName("addImportsRelativeToBasePackage")
        .build();

    public static final CodeStyleProperty<Boolean> DO_NOT_CHANGE_LOCAL_IMPORTS_ON_OPTIMIZE =
        GROUP.bool("DO_NOT_CHANGE_LOCAL_IMPORTS_ON_OPTIMIZE")
            .title(ScalaCodeStyleLocalize.optionDoNotChangeLocalImportsOnOptimize())
            .defaultValue(true)
            .oldName("doNotChangeLocalImportsOnOptimize")
            .build();

    public static final CodeStyleProperty<Boolean> SORT_IMPORTS = GROUP.bool("SORT_IMPORTS")
        .title(ScalaCodeStyleLocalize.optionSortImports())
        .defaultValue(true)
        .oldName("sortImports")
        .build();

    public static final CodeStyleProperty<Boolean> SORT_AS_SCALASTYLE = GROUP.bool("SORT_AS_SCALASTYLE")
        .title(ScalaCodeStyleLocalize.optionSortAsScalastyle())
        .oldName("sortAsScalastyle")
        .build();

    public static final CodeStyleProperty<Boolean> COLLECT_IMPORTS_TOGETHER = GROUP.bool("COLLECT_IMPORTS_TOGETHER")
        .title(ScalaCodeStyleLocalize.optionCollectImportsTogether())
        .defaultValue(true)
        .oldName("collectImports")
        .build();

    public static final CodeStyleProperty<Boolean> IMPORT_SHORTEST_PATH_FOR_AMBIGUOUS_REFERENCES =
        GROUP.bool("IMPORT_SHORTEST_PATH_FOR_AMBIGUOUS_REFERENCES")
            .title(ScalaCodeStyleLocalize.optionImportShortestPathForAmbiguousReferences())
            .defaultValue(true)
            .oldName("importShortestPathForAmbiguousReferences")
            .build();

    public static final CodeStyleProperty<List<String>> IMPORTS_WITH_PREFIX = GROUP.list("IMPORTS_WITH_PREFIX")
        .title(ScalaCodeStyleLocalize.optionImportsWithPrefix())
        .defaultValue(DEFAULT_IMPORTS_WITH_PREFIX)
        .oldName("importsWithPrefix")
        .oldXml(ScalaCodeStyle::readOldList)
        .build();

    public static final CodeStyleProperty<List<String>> IMPORT_LAYOUT = GROUP.list("IMPORT_LAYOUT")
        .title(ScalaCodeStyleLocalize.optionImportLayout())
        .defaultValue(DEFAULT_IMPORT_LAYOUT)
        .oldName("importLayout")
        .oldXml(ScalaCodeStyle::readOldList)
        .build();

    public static final CodeStyleProperty<List<String>> ALWAYS_USED_IMPORTS = GROUP.list("ALWAYS_USED_IMPORTS")
        .title(ScalaCodeStyleLocalize.optionAlwaysUsedImports())
        .oldName("alwaysUsedImports")
        .oldXml(ScalaCodeStyle::readOldList)
        .build();

    public static final CodeStyleProperty<Boolean> MULTILINE_STRING_OPENING_QUOTES_ON_NEW_LINE =
        GROUP.bool("MULTILINE_STRING_OPENING_QUOTES_ON_NEW_LINE")
            .title(ScalaCodeStyleLocalize.optionMultilineStringOpeningQuotesOnNewLine())
            .defaultValue(true)
            .oldName("MULTI_LINE_QUOTES_ON_NEW_LINE")
            .build();

    public static final CodeStyleProperty<Boolean> MULTILINE_STRING_CLOSING_QUOTES_ON_NEW_LINE =
        GROUP.bool("MULTILINE_STRING_CLOSING_QUOTES_ON_NEW_LINE")
            .title(ScalaCodeStyleLocalize.optionMultilineStringClosingQuotesOnNewLine())
            .build();

    public static final CodeStyleProperty<Boolean> MULTILINE_STRING_ALIGN_DANGLING_CLOSING_QUOTES =
        GROUP.bool("MULTILINE_STRING_ALIGN_DANGLING_CLOSING_QUOTES")
            .title(ScalaCodeStyleLocalize.optionMultilineStringAlignDanglingClosingQuotes())
            .build();

    public static final CodeStyleProperty<Boolean> MULTILINE_STRING_INSERT_MARGIN_ON_ENTER =
        GROUP.bool("MULTILINE_STRING_INSERT_MARGIN_ON_ENTER")
            .title(ScalaCodeStyleLocalize.optionMultilineStringInsertMarginOnEnter())
            .defaultValue(true)
            .build();

    public static final CodeStyleProperty<Boolean> MULTILINE_STRING_PROCESS_MARGIN_ON_COPY_PASTE =
        GROUP.bool("MULTILINE_STRING_PROCESS_MARGIN_ON_COPY_PASTE")
            .title(ScalaCodeStyleLocalize.optionMultilineStringProcessMarginOnCopyPaste())
            .defaultValue(true)
            .oldName("PROCESS_MARGIN_ON_COPY_PASTE")
            .build();

    public static final CodeStyleProperty<String> MULTILINE_STRING_MARGIN_CHAR =
        GROUP.value("MULTILINE_STRING_MARGIN_CHAR", "|", text -> text.length() == 1 ? text : null, text -> text)
            .title(ScalaCodeStyleLocalize.optionMultilineStringMarginChar())
            .oldName("MARGIN_CHAR")
            .build();

    public static final CodeStyleProperty<Integer> MULTILINE_STRING_MARGIN_INDENT =
        GROUP.integer("MULTILINE_STRING_MARGIN_INDENT", 0, MAX_COUNT)
            .title(ScalaCodeStyleLocalize.optionMultilineStringMarginIndent())
            .defaultValue(2)
            .oldName("MULTI_LINE_STRING_MARGIN_INDENT")
            .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_PUBLIC_MEMBER = GROUP.bool("TYPE_ANNOTATION_PUBLIC_MEMBER")
        .title(ScalaCodeStyleLocalize.optionTypeAnnotationPublicMember())
        .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsUseFor())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_PROTECTED_MEMBER = GROUP.bool("TYPE_ANNOTATION_PROTECTED_MEMBER")
        .title(ScalaCodeStyleLocalize.optionTypeAnnotationProtectedMember())
        .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsUseFor())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_PRIVATE_MEMBER = GROUP.bool("TYPE_ANNOTATION_PRIVATE_MEMBER")
        .title(ScalaCodeStyleLocalize.optionTypeAnnotationPrivateMember())
        .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsUseFor())
        .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_LOCAL_DEFINITION = GROUP.bool("TYPE_ANNOTATION_LOCAL_DEFINITION")
        .title(ScalaCodeStyleLocalize.optionTypeAnnotationLocalDefinition())
        .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsUseFor())
        .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_FUNCTION_PARAMETER = GROUP.bool("TYPE_ANNOTATION_FUNCTION_PARAMETER")
        .title(ScalaCodeStyleLocalize.optionTypeAnnotationFunctionParameter())
        .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsUseFor())
        .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_UNDERSCORE_PARAMETER = GROUP.bool("TYPE_ANNOTATION_UNDERSCORE_PARAMETER")
        .title(ScalaCodeStyleLocalize.optionTypeAnnotationUnderscoreParameter())
        .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsUseFor())
        .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_IMPLICIT_MODIFIER = GROUP.bool("TYPE_ANNOTATION_IMPLICIT_MODIFIER")
        .title(ScalaCodeStyleLocalize.optionTypeAnnotationImplicitModifier())
        .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsEnforceFor())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_UNIT_TYPE = GROUP.bool("TYPE_ANNOTATION_UNIT_TYPE")
        .title(ScalaCodeStyleLocalize.optionTypeAnnotationUnitType())
        .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsEnforceFor())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_STRUCTURAL_TYPE = GROUP.bool("TYPE_ANNOTATION_STRUCTURAL_TYPE")
        .title(ScalaCodeStyleLocalize.optionTypeAnnotationStructuralType())
        .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsEnforceFor())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_EXCLUDE_MEMBER_OF_ANONYMOUS_CLASS =
        GROUP.bool("TYPE_ANNOTATION_EXCLUDE_MEMBER_OF_ANONYMOUS_CLASS")
            .title(ScalaCodeStyleLocalize.optionTypeAnnotationExcludeMemberOfAnonymousClass())
            .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsExceptWhen())
            .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_EXCLUDE_MEMBER_OF_PRIVATE_CLASS =
        GROUP.bool("TYPE_ANNOTATION_EXCLUDE_MEMBER_OF_PRIVATE_CLASS")
            .title(ScalaCodeStyleLocalize.optionTypeAnnotationExcludeMemberOfPrivateClass())
            .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsExceptWhen())
            .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_EXCLUDE_CONSTANT = GROUP.bool("TYPE_ANNOTATION_EXCLUDE_CONSTANT")
        .title(ScalaCodeStyleLocalize.optionTypeAnnotationExcludeConstant())
        .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsExceptWhen())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_EXCLUDE_WHEN_TYPE_IS_STABLE =
        GROUP.bool("TYPE_ANNOTATION_EXCLUDE_WHEN_TYPE_IS_STABLE")
            .title(ScalaCodeStyleLocalize.optionTypeAnnotationExcludeWhenTypeIsStable())
            .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsExceptWhen())
            .defaultValue(true)
            .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_EXCLUDE_IN_TEST_SOURCES =
        GROUP.bool("TYPE_ANNOTATION_EXCLUDE_IN_TEST_SOURCES")
            .title(ScalaCodeStyleLocalize.optionTypeAnnotationExcludeInTestSources())
            .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsExceptWhen())
            .build();

    public static final CodeStyleProperty<Boolean> TYPE_ANNOTATION_EXCLUDE_IN_DIALECT_SOURCES =
        GROUP.bool("TYPE_ANNOTATION_EXCLUDE_IN_DIALECT_SOURCES")
            .title(ScalaCodeStyleLocalize.optionTypeAnnotationExcludeInDialectSources())
            .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsExceptWhen())
            .defaultValue(true)
            .build();

    public static final CodeStyleProperty<List<String>> TYPE_ANNOTATION_EXCLUDE_MEMBER_OF = GROUP.list("TYPE_ANNOTATION_EXCLUDE_MEMBER_OF")
        .title(ScalaCodeStyleLocalize.optionTypeAnnotationExcludeMemberOf())
        .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsExceptWhen())
        .defaultValue(List.of("junit.framework.TestCase", "scala.App"))
        .oldXml(ScalaCodeStyle::readOldList)
        .build();

    public static final CodeStyleProperty<List<String>> TYPE_ANNOTATION_EXCLUDE_ANNOTATED_WITH =
        GROUP.list("TYPE_ANNOTATION_EXCLUDE_ANNOTATED_WITH")
            .title(ScalaCodeStyleLocalize.optionTypeAnnotationExcludeAnnotatedWith())
            .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsExceptWhen())
            .defaultValue(List.of("junit.framework.Test", "org.junit.Test"))
            .oldXml(ScalaCodeStyle::readOldList)
            .build();

    public static final CodeStyleProperty<List<String>> TYPE_ANNOTATION_EXCLUDE_WHEN_TYPE_MATCHES =
        GROUP.list("TYPE_ANNOTATION_EXCLUDE_WHEN_TYPE_MATCHES")
            .title(ScalaCodeStyleLocalize.optionTypeAnnotationExcludeWhenTypeMatches())
            .section(ScalaCodeStyleLocalize.sectionTypeAnnotationsExceptWhen())
            .defaultValue(List.of("sbt.*", "slick.*"))
            .oldXml(ScalaCodeStyle::readOldList)
            .build();

    public static final CodeStyleProperty<Boolean> ENFORCE_FUNCTIONAL_SYNTAX_FOR_UNIT = GROUP.bool("ENFORCE_FUNCTIONAL_SYNTAX_FOR_UNIT")
        .title(ScalaCodeStyleLocalize.optionEnforceFunctionalSyntaxForUnit())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> REFORMAT_ON_COMPILE = GROUP.bool("REFORMAT_ON_COMPILE")
        .title(ScalaCodeStyleLocalize.optionReformatOnCompile())
        .build();

    public static final CodeStyleProperty<Boolean> REPLACE_CASE_ARROW_WITH_UNICODE_CHAR = GROUP.bool("REPLACE_CASE_ARROW_WITH_UNICODE_CHAR")
        .title(ScalaCodeStyleLocalize.optionReplaceCaseArrowWithUnicodeChar())
        .build();

    public static final CodeStyleProperty<Boolean> REPLACE_MAP_ARROW_WITH_UNICODE_CHAR = GROUP.bool("REPLACE_MAP_ARROW_WITH_UNICODE_CHAR")
        .title(ScalaCodeStyleLocalize.optionReplaceMapArrowWithUnicodeChar())
        .build();

    public static final CodeStyleProperty<Boolean> REPLACE_FOR_GENERATOR_ARROW_WITH_UNICODE_CHAR =
        GROUP.bool("REPLACE_FOR_GENERATOR_ARROW_WITH_UNICODE_CHAR")
            .title(ScalaCodeStyleLocalize.optionReplaceForGeneratorArrowWithUnicodeChar())
            .build();

    public static final CodeStyleProperty<Boolean> REPLACE_LAMBDA_WITH_GREEK_LETTER = GROUP.bool("REPLACE_LAMBDA_WITH_GREEK_LETTER")
        .title(ScalaCodeStyleLocalize.optionReplaceLambdaWithGreekLetter())
        .build();

    public static final CodeStyleProperty<Boolean> USE_ALTERNATE_CONTINUATION_INDENT_FOR_PARAMS =
        GROUP.bool("USE_ALTERNATE_CONTINUATION_INDENT_FOR_PARAMS")
            .title(ScalaCodeStyleLocalize.optionUseAlternateContinuationIndentForParams())
            .build();

    public static final CodeStyleProperty<Integer> ALTERNATE_CONTINUATION_INDENT_FOR_PARAMS =
        GROUP.integer("ALTERNATE_CONTINUATION_INDENT_FOR_PARAMS", 1, MAX_INDENT)
            .title(ScalaCodeStyleLocalize.optionAlternateContinuationIndentForParams())
            .defaultValue(4)
            .build();

    public static final CodeStyleProperty<Boolean> USE_SCALA3_INDENTATION_BASED_SYNTAX = GROUP.bool("USE_SCALA3_INDENTATION_BASED_SYNTAX")
        .title(ScalaCodeStyleLocalize.optionUseScala3IndentationBasedSyntax())
        .section(ScalaCodeStyleLocalize.sectionScala3())
        .build();

    public static final CodeStyleProperty<TrailingCommaMode> TRAILING_COMMA_MODE = GROUP.choice("TRAILING_COMMA_MODE", TRAILING_COMMAS)
        .title(ScalaCodeStyleLocalize.sectionTrailingComma())
        .section(ScalaCodeStyleLocalize.sectionTrailingComma())
        .build();

    public static final CodeStyleProperty<Boolean> TRAILING_COMMA_ARG_LIST_ENABLED = GROUP.bool("TRAILING_COMMA_ARG_LIST_ENABLED")
        .title(ScalaCodeStyleLocalize.optionTrailingCommaArgListEnabled())
        .section(ScalaCodeStyleLocalize.sectionTrailingComma())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> TRAILING_COMMA_PARAMS_ENABLED = GROUP.bool("TRAILING_COMMA_PARAMS_ENABLED")
        .title(ScalaCodeStyleLocalize.optionTrailingCommaParamsEnabled())
        .section(ScalaCodeStyleLocalize.sectionTrailingComma())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> TRAILING_COMMA_TUPLE_ENABLED = GROUP.bool("TRAILING_COMMA_TUPLE_ENABLED")
        .title(ScalaCodeStyleLocalize.optionTrailingCommaTupleEnabled())
        .section(ScalaCodeStyleLocalize.sectionTrailingComma())
        .build();

    public static final CodeStyleProperty<Boolean> TRAILING_COMMA_PATTERN_ARG_LIST_ENABLED =
        GROUP.bool("TRAILING_COMMA_PATTERN_ARG_LIST_ENABLED")
            .title(ScalaCodeStyleLocalize.optionTrailingCommaPatternArgListEnabled())
            .section(ScalaCodeStyleLocalize.sectionTrailingComma())
            .build();

    public static final CodeStyleProperty<Boolean> TRAILING_COMMA_TYPE_PARAMS_ENABLED = GROUP.bool("TRAILING_COMMA_TYPE_PARAMS_ENABLED")
        .title(ScalaCodeStyleLocalize.optionTrailingCommaTypeParamsEnabled())
        .section(ScalaCodeStyleLocalize.sectionTrailingComma())
        .build();

    public static final CodeStyleProperty<Boolean> TRAILING_COMMA_IMPORT_SELECTOR_ENABLED =
        GROUP.bool("TRAILING_COMMA_IMPORT_SELECTOR_ENABLED")
            .title(ScalaCodeStyleLocalize.optionTrailingCommaImportSelectorEnabled())
            .section(ScalaCodeStyleLocalize.sectionTrailingComma())
            .build();

    public static final CodeStyleProperty<String> IMPLICIT_VALUE_CLASS_PREFIX = GROUP.string("IMPLICIT_VALUE_CLASS_PREFIX")
        .title(ScalaCodeStyleLocalize.optionImplicitValueClassPrefix())
        .section(ScalaCodeStyleLocalize.sectionImplicitClass())
        .build();

    public static final CodeStyleProperty<String> IMPLICIT_VALUE_CLASS_SUFFIX = GROUP.string("IMPLICIT_VALUE_CLASS_SUFFIX")
        .title(ScalaCodeStyleLocalize.optionImplicitValueClassSuffix())
        .section(ScalaCodeStyleLocalize.sectionImplicitClass())
        .defaultValue(DEFAULT_IMPLICIT_VALUE_CLASS_SUFFIX)
        .build();

    private ScalaCodeStyle() {
    }

    public static CodeStyleValues of(CodeStyleSettings settings) {
        return settings.getValues(ScalaLanguage.INSTANCE);
    }

    /**
     * An array or a set of texts, with an element for each of them.
     */
    private static List<String> readOldList(Element option) {
        List<String> texts = new ArrayList<>();
        for (Element list : option.getChildren()) {
            for (Element item : list.getChildren()) {
                String text = item.getAttributeValue("value");
                if (text != null) {
                    texts.add(text);
                }
            }
        }
        return texts;
    }
}
