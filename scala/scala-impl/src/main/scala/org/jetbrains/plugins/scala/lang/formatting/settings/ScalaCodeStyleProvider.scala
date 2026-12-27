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
package org.jetbrains.plugins.scala.lang.formatting.settings

import consulo.annotation.component.ExtensionImpl
import consulo.language.Language
import consulo.language.codeStyle.property.StandardCodeStyle._
import consulo.language.codeStyle.property.{CodeStyleDescription, CodeStylePage, CodeStyleProperty, LanguageCodeStyleProvider, StandardCodeStylePages, StandardIndents}
import consulo.localize.LocalizeValue
import consulo.scala.localize.ScalaCodeStyleLocalize
import org.jetbrains.plugins.scala.api.{ScalaFileType, ScalaLanguage}
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyle._

@ExtensionImpl
final class ScalaCodeStyleProvider extends LanguageCodeStyleProvider {
  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def describe(description: CodeStyleDescription): Unit = {
    description.group(ScalaCodeStyle.GROUP)
    description.defaults()
      .set(INDENT_SIZE, Int.box(2))
      .set(TAB_SIZE, Int.box(2))
      .set(CONTINUATION_INDENT_SIZE, Int.box(2))
      .set(KEEP_FIRST_COLUMN_COMMENT, Boolean.box(false))

    describeFormatter(description)

    description.indents(StandardIndents.SMART)
    description.page(StandardCodeStylePages.INDENTS).sample(ScalaCodeStyleLocalize.codestyleIndents(), ScalaFileType.INSTANCE)

    describeSpaces(description)
    describeWrapping(description)
    describeBlankLines(description)
    describeScalaDoc(description)
    describeImports(description)
    describeMultilineStrings(description)
    describeTypeAnnotations(description)

    description.page(StandardCodeStylePages.CODE_GENERATION)
      .add(LINE_COMMENT_AT_FIRST_COLUMN, LINE_COMMENT_ADD_SPACE, BLOCK_COMMENT_AT_FIRST_COLUMN)

    describeOther(description)
  }

  private def add(section: CodeStylePage.Section, properties: CodeStyleProperty[?]*): Unit =
    properties.foreach(section.add(_))

  private def describeFormatter(description: CodeStyleDescription): Unit = {
    val page = description.page(FORMATTER_PAGE)
    page.section(LocalizeValue.empty()).add(FORMATTER)
    add(
      page.section(ScalaCodeStyleLocalize.formatterScalafmt()),
      SCALAFMT_SHOW_INVALID_CODE_WARNINGS,
      SCALAFMT_USE_INTELLIJ_FORMATTER_FOR_RANGE_FORMAT,
      SCALAFMT_REFORMAT_ON_FILES_SAVE,
      SCALAFMT_FALLBACK_TO_DEFAULT_SETTINGS
    )
    page.section(ScalaCodeStyleLocalize.formatterScalafmt()).add(SCALAFMT_CONFIG_PATH, onChange => new ScalafmtConfigField(onChange))
  }

  private def describeSpaces(description: CodeStyleDescription): Unit = {
    val page = description.page(StandardCodeStylePages.SPACES).sample(ScalaCodeStyleLocalize.codestyleSpaces(), ScalaFileType.INSTANCE)
    page.add(
      SPACE_BEFORE_METHOD_PARENTHESES,
      SPACE_BEFORE_METHOD_CALL_PARENTHESES,
      SPACE_BEFORE_IF_PARENTHESES,
      SPACE_BEFORE_FOR_PARENTHESES,
      SPACE_BEFORE_WHILE_PARENTHESES,
      SPACE_AFTER_MODIFIERS_CONSTRUCTOR,
      SPACE_BEFORE_INFIX_METHOD_CALL_PARENTHESES,
      SPACE_BEFORE_INFIX_OPERATOR_LIKE_METHOD_CALL_PARENTHESES,
      SPACE_BEFORE_INFIX_LIKE_METHOD_PARENTHESES,
      PRESERVE_SPACE_AFTER_METHOD_DECLARATION_NAME,
      SPACE_BEFORE_CLASS_LBRACE,
      SPACE_BEFORE_METHOD_LBRACE,
      SPACE_BEFORE_BRACE_METHOD_CALL,
      SPACE_WITHIN_PARENTHESES,
      SPACE_WITHIN_BRACKETS,
      SPACE_WITHIN_METHOD_PARENTHESES,
      SPACE_WITHIN_METHOD_CALL_PARENTHESES,
      SPACE_WITHIN_EMPTY_METHOD_CALL_PARENTHESES,
      SPACE_WITHIN_IF_PARENTHESES,
      SPACE_WITHIN_FOR_PARENTHESES,
      SPACE_WITHIN_WHILE_PARENTHESES,
      SPACE_INSIDE_SELF_TYPE_BRACES,
      SPACES_IN_IMPORTS,
      SPACES_IN_ONE_LINE_BLOCKS,
      SPACE_AFTER_COMMA,
      SPACE_AFTER_SEMICOLON,
      SPACE_BEFORE_TYPE_COLON,
      SPACE_AFTER_TYPE_COLON,
      SPACE_INSIDE_CLOSURE_BRACES,
      SPACES_AROUND_AT_IN_PATTERNS,
      NEWLINE_AFTER_ANNOTATIONS,
      KEEP_COMMENTS_ON_SAME_LINE
    )
    page.section(SPACE_BEFORE_TYPE_PARAMETER_LIST.getSection)
      .add(SPACE_BEFORE_TYPE_PARAMETER_LIST, ScalaCodeStyleLocalize.optionSpaceBeforeSquareBracket())
    page.add(
      SPACE_BEFORE_TYPE_PARAMETER_IN_DEF_LIST,
      SPACE_BEFORE_TYPE_PARAMETER_LEADING_CONTEXT_BOUND_COLON,
      SPACE_BEFORE_TYPE_PARAMETER_LEADING_CONTEXT_BOUND_COLON_HK,
      SPACE_BEFORE_TYPE_PARAMETER_REST_CONTEXT_BOUND_COLONS
    )
  }

  private def describeWrapping(description: CodeStyleDescription): Unit = {
    val page = description.page(StandardCodeStylePages.WRAPPING)
      .sample(ScalaCodeStyleLocalize.codestyleWrapping(), ScalaFileType.INSTANCE)
    page.add(
      RIGHT_MARGIN,
      VISUAL_GUIDES,
      WRAP_ON_TYPING,
      KEEP_LINE_BREAKS,
      KEEP_FIRST_COLUMN_COMMENT,
      KEEP_SIMPLE_BLOCKS_IN_ONE_LINE,
      KEEP_SIMPLE_METHODS_IN_ONE_LINE,
      KEEP_ONE_LINE_LAMBDAS_IN_ARG_LIST,
      WRAP_LONG_LINES,
      CLASS_BRACE_STYLE,
      METHOD_BRACE_STYLE,
      BRACE_STYLE
    )

    // the language calls these otherwise
    val extendsWithList = ScalaCodeStyleLocalize.sectionExtendsWithList()
    page.section(extendsWithList)
      .add(EXTENDS_LIST_WRAP, extendsWithList)
      .add(ALIGN_EXTENDS_WITH)
      .add(WRAP_BEFORE_WITH_KEYWORD)
    page.add(EXTENDS_KEYWORD_WRAP)
    page.add(
      PLACE_SELF_TYPE_ON_NEW_LINE,
      METHOD_BRACE_FORCE,
      METHOD_PARAMETERS_WRAP,
      ALIGN_MULTILINE_PARAMETERS,
      METHOD_PARAMETERS_LPAREN_ON_NEXT_LINE,
      METHOD_PARAMETERS_RPAREN_ON_NEXT_LINE,
      NOT_CONTINUATION_INDENT_FOR_PARAMS,
      ALIGN_PARAMETER_TYPES_IN_MULTILINE_DECLARATIONS,
      INDENT_FIRST_PARAMETER,
      INDENT_FIRST_PARAMETER_CLAUSE,
      CALL_PARAMETERS_WRAP,
      ALIGN_MULTILINE_PARAMETERS_IN_CALLS,
      PREFER_PARAMETERS_WRAP,
      CALL_PARAMETERS_NEW_LINE_AFTER_LPAREN,
      CALL_PARAMETERS_RPAREN_ON_NEXT_LINE,
      INDENT_BRACED_FUNCTION_ARGS,
      DO_NOT_ALIGN_BLOCK_EXPR_PARAMS,
      METHOD_CALL_CHAIN_WRAP,
      WRAP_FIRST_METHOD_IN_CALL_CHAIN,
      ALIGN_MULTILINE_CHAINED_METHODS,
      INDENT_FEWER_BRACES_IN_METHOD_CALL_CHAINS,
      CLOSURE_BRACE_FORCE,
      PLACE_CLOSURE_PARAMETERS_ON_NEW_LINE,
      IF_BRACE_FORCE,
      ELSE_ON_NEW_LINE,
      SPECIAL_ELSE_IF_TREATMENT,
      ALIGN_IF_ELSE,
      FOR_STATEMENT_WRAP,
      ALIGN_MULTILINE_FOR
    )
    page.section(FOR_STATEMENT_WRAP.getSection).add(FOR_BRACE_FORCE, ScalaCodeStyleLocalize.optionForceYieldBraces())
    page.add(
      INDENT_YIELD_AFTER_ONE_LINE_ENUMERATORS,
      WHILE_BRACE_FORCE,
      DOWHILE_BRACE_FORCE,
      WHILE_ON_NEW_LINE
    )
    add(
      page.section(ScalaCodeStyleLocalize.sectionMatchStatement()),
      INDENT_CASE_FROM_SWITCH,
      DO_NOT_INDENT_CASE_CLAUSE_BODY,
      ALIGN_IN_COLUMNS_CASE_BRANCH,
      ALIGN_COMPOSITE_PATTERN,
      CASE_CLAUSE_BRACE_FORCE
    )
    page.add(CATCH_ON_NEW_LINE, FINALLY_ON_NEW_LINE, TRY_BRACE_FORCE, FINALLY_BRACE_FORCE)

    val infixExpressions = ScalaCodeStyleLocalize.sectionInfixExpressions()
    page.section(infixExpressions).add(BINARY_OPERATION_WRAP, infixExpressions)
    add(
      page.section(infixExpressions),
      ALIGN_MULTILINE_BINARY_OPERATION,
      ALIGN_MULTILINE_PARENTHESIZED_EXPRESSION,
      PARENTHESES_EXPRESSION_LPAREN_WRAP,
      PARENTHESES_EXPRESSION_RPAREN_WRAP
    )
    page.add(
      DO_NOT_INDENT_TUPLES_CLOSE_BRACE,
      ALIGN_TUPLE_ELEMENTS,
      INDENT_TYPE_ARGUMENTS,
      INDENT_TYPE_PARAMETERS,
      KEEP_XML_FORMATTING,
      ALIGN_GROUP_FIELD_DECLARATIONS,
      MODIFIER_LIST_WRAP,
      CLASS_ANNOTATION_WRAP,
      METHOD_ANNOTATION_WRAP,
      FIELD_ANNOTATION_WRAP,
      PARAMETER_ANNOTATION_WRAP,
      VARIABLE_ANNOTATION_WRAP
    )
  }

  private def describeBlankLines(description: CodeStyleDescription): Unit =
    description.page(StandardCodeStylePages.BLANK_LINES)
      .sample(ScalaCodeStyleLocalize.codestyleBlanklines(), ScalaFileType.INSTANCE)
      .add(
        KEEP_BLANK_LINES_IN_DECLARATIONS,
        KEEP_BLANK_LINES_IN_CODE,
        KEEP_BLANK_LINES_BEFORE_RBRACE,
        BLANK_LINES_BEFORE_PACKAGE,
        BLANK_LINES_AFTER_PACKAGE,
        BLANK_LINES_BEFORE_IMPORTS,
        BLANK_LINES_AFTER_IMPORTS,
        BLANK_LINES_AROUND_CLASS,
        BLANK_LINES_AFTER_CLASS_HEADER,
        BLANK_LINES_BEFORE_CLASS_END,
        BLANK_LINES_AFTER_ANONYMOUS_CLASS_HEADER,
        BLANK_LINES_AROUND_FIELD_IN_INTERFACE,
        BLANK_LINES_AROUND_FIELD,
        BLANK_LINES_AROUND_METHOD_IN_INTERFACE,
        BLANK_LINES_AROUND_METHOD,
        BLANK_LINES_BEFORE_METHOD_BODY,
        BLANK_LINES_AROUND_METHOD_IN_INNER_SCOPES,
        BLANK_LINES_AROUND_FIELD_IN_INNER_SCOPES,
        BLANK_LINES_AROUND_CLASS_IN_INNER_SCOPES
      )

  private def describeScalaDoc(description: CodeStyleDescription): Unit = {
    val page = description.page(SCALADOC_PAGE)
      .sample(ScalaCodeStyleLocalize.codestyleScaladoc(), ScalaFileType.INSTANCE)
      .sampleRightMargin(47)
    page.section(LocalizeValue.empty()).add(ENABLE_SCALADOC_FORMATTING).add(USE_SCALADOC2_FORMATTING)
    page.add(
      SD_ALIGN_PARAMETERS_COMMENTS,
      SD_ALIGN_EXCEPTION_COMMENTS,
      SD_ALIGN_RETURN_COMMENTS,
      SD_ALIGN_OTHER_TAGS_COMMENTS,
      SD_ALIGN_LIST_ITEM_CONTENT,
      SD_KEEP_BLANK_LINES_BETWEEN_TAGS,
      SD_BLANK_LINE_BEFORE_TAGS,
      SD_BLANK_LINE_AFTER_PARAMETERS_COMMENTS,
      SD_BLANK_LINE_AFTER_RETURN_COMMENTS,
      SD_BLANK_LINE_BETWEEN_PARAMETERS,
      SD_BLANK_LINE_BEFORE_PARAMETERS,
      SD_PRESERVE_SPACES_IN_TAGS
    )
  }

  private def describeImports(description: CodeStyleDescription): Unit = {
    val section = description.page(IMPORTS_PAGE).section(LocalizeValue.empty())
    section
      .add(CLASS_COUNT_TO_USE_IMPORT_ON_DEMAND)
      .add(FORCE_SCALA2_IMPORT_SYNTAX_IN_SOURCE3)
      .add(ADD_IMPORT_MOST_CLOSE_TO_REFERENCE)
      .add(ADD_FULL_QUALIFIED_IMPORTS)
      .child(ADD_IMPORTS_RELATIVE_TO_BASE_PACKAGE)
      .add(DO_NOT_CHANGE_LOCAL_IMPORTS_ON_OPTIMIZE)
      .add(SORT_IMPORTS)
      .child(SORT_AS_SCALASTYLE)
      .add(COLLECT_IMPORTS_TOGETHER)
      .add(IMPORT_SHORTEST_PATH_FOR_AMBIGUOUS_REFERENCES)
      .add(IMPORTS_WITH_PREFIX, onChange => new ImportListField(IMPORTS_WITH_PREFIX.getTitle, false, onChange))
      .add(IMPORT_LAYOUT, onChange => new ImportListField(IMPORT_LAYOUT.getTitle, true, onChange))
      .add(ALWAYS_USED_IMPORTS, onChange => new ImportListField(ALWAYS_USED_IMPORTS.getTitle, false, onChange))
  }

  private def describeMultilineStrings(description: CodeStyleDescription): Unit =
    add(
      description.page(MULTILINE_STRINGS_PAGE).section(LocalizeValue.empty()),
      MULTILINE_STRING_OPENING_QUOTES_ON_NEW_LINE,
      MULTILINE_STRING_CLOSING_QUOTES_ON_NEW_LINE,
      MULTILINE_STRING_ALIGN_DANGLING_CLOSING_QUOTES,
      MULTILINE_STRING_INSERT_MARGIN_ON_ENTER,
      MULTILINE_STRING_PROCESS_MARGIN_ON_COPY_PASTE,
      MULTILINE_STRING_MARGIN_CHAR,
      MULTILINE_STRING_MARGIN_INDENT
    )

  private def describeTypeAnnotations(description: CodeStyleDescription): Unit =
    description.page(TYPE_ANNOTATIONS_PAGE).add(
      TYPE_ANNOTATION_PUBLIC_MEMBER,
      TYPE_ANNOTATION_PROTECTED_MEMBER,
      TYPE_ANNOTATION_PRIVATE_MEMBER,
      TYPE_ANNOTATION_LOCAL_DEFINITION,
      TYPE_ANNOTATION_FUNCTION_PARAMETER,
      TYPE_ANNOTATION_UNDERSCORE_PARAMETER,
      TYPE_ANNOTATION_IMPLICIT_MODIFIER,
      TYPE_ANNOTATION_UNIT_TYPE,
      TYPE_ANNOTATION_STRUCTURAL_TYPE,
      TYPE_ANNOTATION_EXCLUDE_MEMBER_OF_ANONYMOUS_CLASS,
      TYPE_ANNOTATION_EXCLUDE_MEMBER_OF_PRIVATE_CLASS,
      TYPE_ANNOTATION_EXCLUDE_CONSTANT,
      TYPE_ANNOTATION_EXCLUDE_WHEN_TYPE_IS_STABLE,
      TYPE_ANNOTATION_EXCLUDE_IN_TEST_SOURCES,
      TYPE_ANNOTATION_EXCLUDE_IN_DIALECT_SOURCES,
      TYPE_ANNOTATION_EXCLUDE_MEMBER_OF,
      TYPE_ANNOTATION_EXCLUDE_ANNOTATED_WITH,
      TYPE_ANNOTATION_EXCLUDE_WHEN_TYPE_MATCHES
    )

  private def describeOther(description: CodeStyleDescription): Unit = {
    val page = description.page(OTHER_PAGE)
    page.section(LocalizeValue.empty())
      .add(ENFORCE_FUNCTIONAL_SYNTAX_FOR_UNIT)
      .add(REFORMAT_ON_COMPILE)
      .add(REPLACE_CASE_ARROW_WITH_UNICODE_CHAR)
      .add(REPLACE_MAP_ARROW_WITH_UNICODE_CHAR)
      .add(REPLACE_FOR_GENERATOR_ARROW_WITH_UNICODE_CHAR)
      .add(REPLACE_LAMBDA_WITH_GREEK_LETTER)
      .add(USE_ALTERNATE_CONTINUATION_INDENT_FOR_PARAMS)
      .add(ALTERNATE_CONTINUATION_INDENT_FOR_PARAMS)
    page.add(
      USE_SCALA3_INDENTATION_BASED_SYNTAX,
      TRAILING_COMMA_MODE,
      TRAILING_COMMA_ARG_LIST_ENABLED,
      TRAILING_COMMA_PARAMS_ENABLED,
      TRAILING_COMMA_TUPLE_ENABLED,
      TRAILING_COMMA_PATTERN_ARG_LIST_ENABLED,
      TRAILING_COMMA_TYPE_PARAMS_ENABLED,
      TRAILING_COMMA_IMPORT_SELECTOR_ENABLED,
      IMPLICIT_VALUE_CLASS_PREFIX,
      IMPLICIT_VALUE_CLASS_SUFFIX
    )
  }
}
