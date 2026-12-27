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

import consulo.language.codeStyle.property.{CodeStyleProperty, CodeStyleValues}
import consulo.language.codeStyle.{CodeStyle, CodeStyleSettings}
import consulo.project.Project
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyle.TrailingCommaMode
import org.jetbrains.plugins.scala.lang.refactoring.util.ScalaNamesUtil
import org.jspecify.annotations.Nullable

import scala.collection.immutable.ArraySeq

/**
 * The options of [[ScalaCodeStyle]] as the formatter reads them. Nothing is kept here, a change goes to the values.
 */
final class ScalaCodeStyleSettings(val values: CodeStyleValues) {
  private def bool(property: CodeStyleProperty[java.lang.Boolean]): Boolean = values.get(property).booleanValue

  private def int(property: CodeStyleProperty[Integer]): Int = values.get(property).intValue

  private def set(property: CodeStyleProperty[java.util.List[String]]): java.util.Set[String] =
    new java.util.LinkedHashSet[String](values.get(property))

  def FORMATTER: Int = int(ScalaCodeStyle.FORMATTER)
  def SCALAFMT_CONFIG_PATH: String = values.get(ScalaCodeStyle.SCALAFMT_CONFIG_PATH)
  def SCALAFMT_SHOW_INVALID_CODE_WARNINGS: Boolean = bool(ScalaCodeStyle.SCALAFMT_SHOW_INVALID_CODE_WARNINGS)
  def SCALAFMT_USE_INTELLIJ_FORMATTER_FOR_RANGE_FORMAT: Boolean = bool(ScalaCodeStyle.SCALAFMT_USE_INTELLIJ_FORMATTER_FOR_RANGE_FORMAT)
  def SCALAFMT_REFORMAT_ON_FILES_SAVE: Boolean = bool(ScalaCodeStyle.SCALAFMT_REFORMAT_ON_FILES_SAVE)
  def SCALAFMT_FALLBACK_TO_DEFAULT_SETTINGS: Boolean = bool(ScalaCodeStyle.SCALAFMT_FALLBACK_TO_DEFAULT_SETTINGS)
  def WRAP_BEFORE_WITH_KEYWORD: Boolean = bool(ScalaCodeStyle.WRAP_BEFORE_WITH_KEYWORD)
  def ALIGN_EXTENDS_WITH: Int = int(ScalaCodeStyle.ALIGN_EXTENDS_WITH)
  def METHOD_BRACE_FORCE: Int = values.get(ScalaCodeStyle.METHOD_BRACE_FORCE).intValue
  def TRY_BRACE_FORCE: Int = values.get(ScalaCodeStyle.TRY_BRACE_FORCE).intValue
  def FINALLY_BRACE_FORCE: Int = values.get(ScalaCodeStyle.FINALLY_BRACE_FORCE).intValue
  def CLOSURE_BRACE_FORCE: Int = values.get(ScalaCodeStyle.CLOSURE_BRACE_FORCE).intValue
  def CASE_CLAUSE_BRACE_FORCE: Int = values.get(ScalaCodeStyle.CASE_CLAUSE_BRACE_FORCE).intValue
  def PLACE_CLOSURE_PARAMETERS_ON_NEW_LINE: Boolean = bool(ScalaCodeStyle.PLACE_CLOSURE_PARAMETERS_ON_NEW_LINE)
  def PLACE_SELF_TYPE_ON_NEW_LINE: Boolean = bool(ScalaCodeStyle.PLACE_SELF_TYPE_ON_NEW_LINE)
  def ALIGN_IF_ELSE: Boolean = bool(ScalaCodeStyle.ALIGN_IF_ELSE)
  def NOT_CONTINUATION_INDENT_FOR_PARAMS: Boolean = bool(ScalaCodeStyle.NOT_CONTINUATION_INDENT_FOR_PARAMS)
  def ALIGN_PARAMETER_TYPES_IN_MULTILINE_DECLARATIONS: Int = int(ScalaCodeStyle.ALIGN_PARAMETER_TYPES_IN_MULTILINE_DECLARATIONS)
  def INDENT_FIRST_PARAMETER: Boolean = bool(ScalaCodeStyle.INDENT_FIRST_PARAMETER)
  def INDENT_FIRST_PARAMETER_CLAUSE: Boolean = bool(ScalaCodeStyle.INDENT_FIRST_PARAMETER_CLAUSE)
  def ALIGN_IN_COLUMNS_CASE_BRANCH: Boolean = bool(ScalaCodeStyle.ALIGN_IN_COLUMNS_CASE_BRANCH)
  def ALIGN_COMPOSITE_PATTERN: Boolean = bool(ScalaCodeStyle.ALIGN_COMPOSITE_PATTERN)
  def DO_NOT_INDENT_CASE_CLAUSE_BODY: Boolean = bool(ScalaCodeStyle.DO_NOT_INDENT_CASE_CLAUSE_BODY)
  def DO_NOT_ALIGN_BLOCK_EXPR_PARAMS: Boolean = bool(ScalaCodeStyle.DO_NOT_ALIGN_BLOCK_EXPR_PARAMS)
  def INDENT_BRACED_FUNCTION_ARGS: Boolean = bool(ScalaCodeStyle.INDENT_BRACED_FUNCTION_ARGS)
  def CALL_PARAMETERS_NEW_LINE_AFTER_LPAREN: Int = int(ScalaCodeStyle.CALL_PARAMETERS_NEW_LINE_AFTER_LPAREN)
  def DO_NOT_INDENT_TUPLES_CLOSE_BRACE: Boolean = bool(ScalaCodeStyle.DO_NOT_INDENT_TUPLES_CLOSE_BRACE)
  def ALIGN_TUPLE_ELEMENTS: Boolean = bool(ScalaCodeStyle.ALIGN_TUPLE_ELEMENTS)
  def INDENT_YIELD_AFTER_ONE_LINE_ENUMERATORS: Boolean = bool(ScalaCodeStyle.INDENT_YIELD_AFTER_ONE_LINE_ENUMERATORS)
  def INDENT_TYPE_ARGUMENTS: Boolean = bool(ScalaCodeStyle.INDENT_TYPE_ARGUMENTS)
  def INDENT_TYPE_PARAMETERS: Boolean = bool(ScalaCodeStyle.INDENT_TYPE_PARAMETERS)
  def INDENT_FEWER_BRACES_IN_METHOD_CALL_CHAINS: Boolean = bool(ScalaCodeStyle.INDENT_FEWER_BRACES_IN_METHOD_CALL_CHAINS)
  def KEEP_XML_FORMATTING: Boolean = bool(ScalaCodeStyle.KEEP_XML_FORMATTING)
  def KEEP_ONE_LINE_LAMBDAS_IN_ARG_LIST: Boolean = bool(ScalaCodeStyle.KEEP_ONE_LINE_LAMBDAS_IN_ARG_LIST)
  def NEW_LINE_AFTER_CASE_CLAUSE_ARROW_WHEN_MULTILINE_BODY: Boolean =
    bool(ScalaCodeStyle.NEW_LINE_AFTER_CASE_CLAUSE_ARROW_WHEN_MULTILINE_BODY)
  def SPACE_AFTER_MODIFIERS_CONSTRUCTOR: Boolean = bool(ScalaCodeStyle.SPACE_AFTER_MODIFIERS_CONSTRUCTOR)
  def SPACE_BEFORE_INFIX_METHOD_CALL_PARENTHESES: Boolean = bool(ScalaCodeStyle.SPACE_BEFORE_INFIX_METHOD_CALL_PARENTHESES)
  def SPACE_BEFORE_INFIX_OPERATOR_LIKE_METHOD_CALL_PARENTHESES: Boolean =
    bool(ScalaCodeStyle.SPACE_BEFORE_INFIX_OPERATOR_LIKE_METHOD_CALL_PARENTHESES)
  def SPACE_BEFORE_INFIX_LIKE_METHOD_PARENTHESES: Boolean = bool(ScalaCodeStyle.SPACE_BEFORE_INFIX_LIKE_METHOD_PARENTHESES)
  def PRESERVE_SPACE_AFTER_METHOD_DECLARATION_NAME: Boolean = bool(ScalaCodeStyle.PRESERVE_SPACE_AFTER_METHOD_DECLARATION_NAME)
  def SPACE_BEFORE_BRACE_METHOD_CALL: Boolean = bool(ScalaCodeStyle.SPACE_BEFORE_BRACE_METHOD_CALL)
  def SPACE_AFTER_TYPE_COLON: Boolean = bool(ScalaCodeStyle.SPACE_AFTER_TYPE_COLON)
  def SPACE_BEFORE_TYPE_COLON: Boolean = bool(ScalaCodeStyle.SPACE_BEFORE_TYPE_COLON)
  def SPACE_INSIDE_CLOSURE_BRACES: Boolean = bool(ScalaCodeStyle.SPACE_INSIDE_CLOSURE_BRACES)
  def SPACES_AROUND_AT_IN_PATTERNS: Boolean = bool(ScalaCodeStyle.SPACES_AROUND_AT_IN_PATTERNS)
  def NEWLINE_AFTER_ANNOTATIONS: Boolean = bool(ScalaCodeStyle.NEWLINE_AFTER_ANNOTATIONS)
  def KEEP_COMMENTS_ON_SAME_LINE: Boolean = bool(ScalaCodeStyle.KEEP_COMMENTS_ON_SAME_LINE)
  def SPACE_BEFORE_TYPE_PARAMETER_IN_DEF_LIST: Boolean = bool(ScalaCodeStyle.SPACE_BEFORE_TYPE_PARAMETER_IN_DEF_LIST)
  def SPACE_BEFORE_TYPE_PARAMETER_LEADING_CONTEXT_BOUND_COLON: Boolean =
    bool(ScalaCodeStyle.SPACE_BEFORE_TYPE_PARAMETER_LEADING_CONTEXT_BOUND_COLON)
  def SPACE_BEFORE_TYPE_PARAMETER_LEADING_CONTEXT_BOUND_COLON_HK: Boolean =
    bool(ScalaCodeStyle.SPACE_BEFORE_TYPE_PARAMETER_LEADING_CONTEXT_BOUND_COLON_HK)
  def SPACE_BEFORE_TYPE_PARAMETER_REST_CONTEXT_BOUND_COLONS: Boolean =
    bool(ScalaCodeStyle.SPACE_BEFORE_TYPE_PARAMETER_REST_CONTEXT_BOUND_COLONS)
  def SPACE_INSIDE_SELF_TYPE_BRACES: Boolean = bool(ScalaCodeStyle.SPACE_INSIDE_SELF_TYPE_BRACES)
  def SPACES_IN_IMPORTS: Boolean = bool(ScalaCodeStyle.SPACES_IN_IMPORTS)
  def SPACES_IN_ONE_LINE_BLOCKS: Boolean = bool(ScalaCodeStyle.SPACES_IN_ONE_LINE_BLOCKS)
  def BLANK_LINES_AROUND_METHOD_IN_INNER_SCOPES: Int = int(ScalaCodeStyle.BLANK_LINES_AROUND_METHOD_IN_INNER_SCOPES)
  def BLANK_LINES_AROUND_FIELD_IN_INNER_SCOPES: Int = int(ScalaCodeStyle.BLANK_LINES_AROUND_FIELD_IN_INNER_SCOPES)
  def BLANK_LINES_AROUND_CLASS_IN_INNER_SCOPES: Int = int(ScalaCodeStyle.BLANK_LINES_AROUND_CLASS_IN_INNER_SCOPES)
  def ENABLE_SCALADOC_FORMATTING: Boolean = bool(ScalaCodeStyle.ENABLE_SCALADOC_FORMATTING)
  def USE_SCALADOC2_FORMATTING: Boolean = bool(ScalaCodeStyle.USE_SCALADOC2_FORMATTING)
  def SD_ALIGN_PARAMETERS_COMMENTS: Boolean = bool(ScalaCodeStyle.SD_ALIGN_PARAMETERS_COMMENTS)
  def SD_ALIGN_EXCEPTION_COMMENTS: Boolean = bool(ScalaCodeStyle.SD_ALIGN_EXCEPTION_COMMENTS)
  def SD_ALIGN_RETURN_COMMENTS: Boolean = bool(ScalaCodeStyle.SD_ALIGN_RETURN_COMMENTS)
  def SD_ALIGN_OTHER_TAGS_COMMENTS: Boolean = bool(ScalaCodeStyle.SD_ALIGN_OTHER_TAGS_COMMENTS)
  def SD_ALIGN_LIST_ITEM_CONTENT: Boolean = bool(ScalaCodeStyle.SD_ALIGN_LIST_ITEM_CONTENT)
  def SD_KEEP_BLANK_LINES_BETWEEN_TAGS: Boolean = bool(ScalaCodeStyle.SD_KEEP_BLANK_LINES_BETWEEN_TAGS)
  def SD_BLANK_LINE_BEFORE_TAGS: Boolean = bool(ScalaCodeStyle.SD_BLANK_LINE_BEFORE_TAGS)
  def SD_BLANK_LINE_AFTER_PARAMETERS_COMMENTS: Boolean = bool(ScalaCodeStyle.SD_BLANK_LINE_AFTER_PARAMETERS_COMMENTS)
  def SD_BLANK_LINE_AFTER_RETURN_COMMENTS: Boolean = bool(ScalaCodeStyle.SD_BLANK_LINE_AFTER_RETURN_COMMENTS)
  def SD_BLANK_LINE_BETWEEN_PARAMETERS: Boolean = bool(ScalaCodeStyle.SD_BLANK_LINE_BETWEEN_PARAMETERS)
  def SD_BLANK_LINE_BEFORE_PARAMETERS: Boolean = bool(ScalaCodeStyle.SD_BLANK_LINE_BEFORE_PARAMETERS)
  def SD_PRESERVE_SPACES_IN_TAGS: Boolean = bool(ScalaCodeStyle.SD_PRESERVE_SPACES_IN_TAGS)
  def MULTILINE_STRING_OPENING_QUOTES_ON_NEW_LINE: Boolean = bool(ScalaCodeStyle.MULTILINE_STRING_OPENING_QUOTES_ON_NEW_LINE)
  def MULTILINE_STRING_CLOSING_QUOTES_ON_NEW_LINE: Boolean = bool(ScalaCodeStyle.MULTILINE_STRING_CLOSING_QUOTES_ON_NEW_LINE)
  def MULTILINE_STRING_ALIGN_DANGLING_CLOSING_QUOTES: Boolean = bool(ScalaCodeStyle.MULTILINE_STRING_ALIGN_DANGLING_CLOSING_QUOTES)
  def MULTILINE_STRING_INSERT_MARGIN_ON_ENTER: Boolean = bool(ScalaCodeStyle.MULTILINE_STRING_INSERT_MARGIN_ON_ENTER)
  def MULTILINE_STRING_PROCESS_MARGIN_ON_COPY_PASTE: Boolean = bool(ScalaCodeStyle.MULTILINE_STRING_PROCESS_MARGIN_ON_COPY_PASTE)
  def MULTILINE_STRING_MARGIN_CHAR: String = values.get(ScalaCodeStyle.MULTILINE_STRING_MARGIN_CHAR)
  def MULTILINE_STRING_MARGIN_INDENT: Int = int(ScalaCodeStyle.MULTILINE_STRING_MARGIN_INDENT)
  def TYPE_ANNOTATION_PUBLIC_MEMBER: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_PUBLIC_MEMBER)
  def TYPE_ANNOTATION_PROTECTED_MEMBER: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_PROTECTED_MEMBER)
  def TYPE_ANNOTATION_PRIVATE_MEMBER: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_PRIVATE_MEMBER)
  def TYPE_ANNOTATION_LOCAL_DEFINITION: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_LOCAL_DEFINITION)
  def TYPE_ANNOTATION_FUNCTION_PARAMETER: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_FUNCTION_PARAMETER)
  def TYPE_ANNOTATION_UNDERSCORE_PARAMETER: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_UNDERSCORE_PARAMETER)
  def TYPE_ANNOTATION_IMPLICIT_MODIFIER: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_IMPLICIT_MODIFIER)
  def TYPE_ANNOTATION_UNIT_TYPE: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_UNIT_TYPE)
  def TYPE_ANNOTATION_STRUCTURAL_TYPE: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_STRUCTURAL_TYPE)
  def TYPE_ANNOTATION_EXCLUDE_MEMBER_OF_ANONYMOUS_CLASS: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_EXCLUDE_MEMBER_OF_ANONYMOUS_CLASS)
  def TYPE_ANNOTATION_EXCLUDE_MEMBER_OF_PRIVATE_CLASS: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_EXCLUDE_MEMBER_OF_PRIVATE_CLASS)
  def TYPE_ANNOTATION_EXCLUDE_CONSTANT: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_EXCLUDE_CONSTANT)
  def TYPE_ANNOTATION_EXCLUDE_WHEN_TYPE_IS_STABLE: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_EXCLUDE_WHEN_TYPE_IS_STABLE)
  def TYPE_ANNOTATION_EXCLUDE_IN_TEST_SOURCES: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_EXCLUDE_IN_TEST_SOURCES)
  def TYPE_ANNOTATION_EXCLUDE_IN_DIALECT_SOURCES: Boolean = bool(ScalaCodeStyle.TYPE_ANNOTATION_EXCLUDE_IN_DIALECT_SOURCES)
  def TYPE_ANNOTATION_EXCLUDE_MEMBER_OF: java.util.Set[String] = set(ScalaCodeStyle.TYPE_ANNOTATION_EXCLUDE_MEMBER_OF)
  def TYPE_ANNOTATION_EXCLUDE_ANNOTATED_WITH: java.util.Set[String] = set(ScalaCodeStyle.TYPE_ANNOTATION_EXCLUDE_ANNOTATED_WITH)
  def TYPE_ANNOTATION_EXCLUDE_WHEN_TYPE_MATCHES: java.util.Set[String] = set(ScalaCodeStyle.TYPE_ANNOTATION_EXCLUDE_WHEN_TYPE_MATCHES)
  def ENFORCE_FUNCTIONAL_SYNTAX_FOR_UNIT: Boolean = bool(ScalaCodeStyle.ENFORCE_FUNCTIONAL_SYNTAX_FOR_UNIT)
  def REFORMAT_ON_COMPILE: Boolean = bool(ScalaCodeStyle.REFORMAT_ON_COMPILE)
  def REPLACE_CASE_ARROW_WITH_UNICODE_CHAR: Boolean = bool(ScalaCodeStyle.REPLACE_CASE_ARROW_WITH_UNICODE_CHAR)
  def REPLACE_MAP_ARROW_WITH_UNICODE_CHAR: Boolean = bool(ScalaCodeStyle.REPLACE_MAP_ARROW_WITH_UNICODE_CHAR)
  def REPLACE_FOR_GENERATOR_ARROW_WITH_UNICODE_CHAR: Boolean = bool(ScalaCodeStyle.REPLACE_FOR_GENERATOR_ARROW_WITH_UNICODE_CHAR)
  def REPLACE_LAMBDA_WITH_GREEK_LETTER: Boolean = bool(ScalaCodeStyle.REPLACE_LAMBDA_WITH_GREEK_LETTER)
  def USE_ALTERNATE_CONTINUATION_INDENT_FOR_PARAMS: Boolean = bool(ScalaCodeStyle.USE_ALTERNATE_CONTINUATION_INDENT_FOR_PARAMS)
  def ALTERNATE_CONTINUATION_INDENT_FOR_PARAMS: Int = int(ScalaCodeStyle.ALTERNATE_CONTINUATION_INDENT_FOR_PARAMS)
  def USE_SCALA3_INDENTATION_BASED_SYNTAX: Boolean = bool(ScalaCodeStyle.USE_SCALA3_INDENTATION_BASED_SYNTAX)
  def TRAILING_COMMA_MODE: TrailingCommaMode = values.get(ScalaCodeStyle.TRAILING_COMMA_MODE)
  def TRAILING_COMMA_ARG_LIST_ENABLED: Boolean = bool(ScalaCodeStyle.TRAILING_COMMA_ARG_LIST_ENABLED)
  def TRAILING_COMMA_PARAMS_ENABLED: Boolean = bool(ScalaCodeStyle.TRAILING_COMMA_PARAMS_ENABLED)
  def TRAILING_COMMA_TUPLE_ENABLED: Boolean = bool(ScalaCodeStyle.TRAILING_COMMA_TUPLE_ENABLED)
  def TRAILING_COMMA_PATTERN_ARG_LIST_ENABLED: Boolean = bool(ScalaCodeStyle.TRAILING_COMMA_PATTERN_ARG_LIST_ENABLED)
  def TRAILING_COMMA_TYPE_PARAMS_ENABLED: Boolean = bool(ScalaCodeStyle.TRAILING_COMMA_TYPE_PARAMS_ENABLED)
  def TRAILING_COMMA_IMPORT_SELECTOR_ENABLED: Boolean = bool(ScalaCodeStyle.TRAILING_COMMA_IMPORT_SELECTOR_ENABLED)
  def IMPLICIT_VALUE_CLASS_PREFIX: String = values.get(ScalaCodeStyle.IMPLICIT_VALUE_CLASS_PREFIX)
  def IMPLICIT_VALUE_CLASS_SUFFIX: String = values.get(ScalaCodeStyle.IMPLICIT_VALUE_CLASS_SUFFIX)

  def USE_SCALAFMT_FORMATTER: Boolean = FORMATTER == ScalaCodeStyle.SCALAFMT_FORMATTER

  def USE_INTELLIJ_FORMATTER: Boolean = FORMATTER == ScalaCodeStyle.INTELLIJ_FORMATTER

  def getContainer: CodeStyleSettings = values.getSettings

  def supportMultilineString: Boolean =
    MULTILINE_STRING_CLOSING_QUOTES_ON_NEW_LINE || MULTILINE_STRING_INSERT_MARGIN_ON_ENTER || MULTILINE_STRING_PROCESS_MARGIN_ON_COPY_PASTE

  def getMarginChar: Char = MULTILINE_STRING_MARGIN_CHAR.charAt(0)

  def getClassCountToUseImportOnDemand: Int = int(ScalaCodeStyle.CLASS_COUNT_TO_USE_IMPORT_ON_DEMAND)

  def isAddImportMostCloseToReference: Boolean = bool(ScalaCodeStyle.ADD_IMPORT_MOST_CLOSE_TO_REFERENCE)

  def isAddFullQualifiedImports: Boolean = bool(ScalaCodeStyle.ADD_FULL_QUALIFIED_IMPORTS)

  def isAddImportsRelativeToBasePackage: Boolean = bool(ScalaCodeStyle.ADD_IMPORTS_RELATIVE_TO_BASE_PACKAGE)

  def isDoNotChangeLocalImportsOnOptimize: Boolean = bool(ScalaCodeStyle.DO_NOT_CHANGE_LOCAL_IMPORTS_ON_OPTIMIZE)

  def isSortImports: Boolean = bool(ScalaCodeStyle.SORT_IMPORTS)

  def isSortAsScalastyle: Boolean = bool(ScalaCodeStyle.SORT_AS_SCALASTYLE)

  def isCollectImports: Boolean = bool(ScalaCodeStyle.COLLECT_IMPORTS_TOGETHER)

  def isForceScala2ImportSyntaxInSource3: Boolean = bool(ScalaCodeStyle.FORCE_SCALA2_IMPORT_SYNTAX_IN_SOURCE3)

  def isImportShortestPathForAmbiguousReferences: Boolean =
    bool(ScalaCodeStyle.IMPORT_SHORTEST_PATH_FOR_AMBIGUOUS_REFERENCES)

  def getImportsWithPrefix: Array[String] = values.get(ScalaCodeStyle.IMPORTS_WITH_PREFIX).toArray(Array.empty[String])

  def getAlwaysUsedImports: Array[String] = values.get(ScalaCodeStyle.ALWAYS_USED_IMPORTS).toArray(Array.empty[String])

  def getImportLayout: Array[String] = values.get(ScalaCodeStyle.IMPORT_LAYOUT).toArray(Array.empty[String])

  def hasImportWithPrefix(@Nullable qualName: String): Boolean =
    qualName != null && qualName.contains(".") && ScalaCodeStyleSettings.nameFitToPatterns(qualName, getImportsWithPrefix)

  def isAlwaysUsedImport(@Nullable qualName: String): Boolean =
    qualName != null && qualName.contains(".") && ScalaCodeStyleSettings.nameFitToPatterns(qualName, getAlwaysUsedImports)
}

object ScalaCodeStyleSettings {
  def of(settings: CodeStyleSettings): ScalaCodeStyleSettings = new ScalaCodeStyleSettings(ScalaCodeStyle.of(settings))

  def getInstance(project: Project): ScalaCodeStyleSettings = of(CodeStyle.getSettings(project))

  /**
   * Checks whether qualified class name fit to the list of patterns.
   * Examples of patterns:
   * "java.util.ArrayList"                              java.util.ArrayList added
   * "scala.collection.mutable._"                       all classes from package scala.collection.mutable added
   * "scala.collection.mutable._._"                     all classes from subpackages and inner classes of scala.collection.mutable
   * "exclude:scala.Option"                             scala.Option excluded
   * "exclude:scala.collection.immutable._"             all classes from package scala.collection.immutable excluded
   */
  private def nameFitToPatterns(qualName: String, patterns: Array[String]): Boolean =
    ScalaNamesUtil.nameFitToPatterns(qualName, ArraySeq.unsafeWrapArray(patterns), true)
}
