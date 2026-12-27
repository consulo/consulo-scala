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
package consulo.scala.it.codeStyle;

import consulo.it.HeadlessApplicationExtension;
import consulo.language.codeStyle.CodeStyleSettings;
import consulo.language.codeStyle.internal.state.CodeStyleSchemeState;
import consulo.language.codeStyle.internal.state.CodeStyleXml;
import consulo.language.codeStyle.property.CodeStyleDescription;
import consulo.language.codeStyle.property.CodeStyleProperty;
import consulo.language.codeStyle.property.CodeStyleValues;
import consulo.language.codeStyle.property.StandardCodeStyle;
import consulo.language.codeStyle.ForceBraces;
import consulo.util.jdom.JDOMUtil;
import org.jetbrains.plugins.scala.api.ScalaLanguage;
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyle;
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyleSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.StringReader;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author VISTALL
 * @since 2026-12-27
 */
@ExtendWith(HeadlessApplicationExtension.class)
public class ScalaCodeStyleTest {
    /**
     * As the versions before the properties have written it.
     */
    private static final String OLD_XML = """
        <value version="173">
          <ScalaCodeStyleSettings>
            <option name="FORMATTER" value="1" />
            <option name="SCALAFMT_CONFIG_PATH" value="conf/my.conf" />
            <option name="METHOD_BRACE_FORCE" value="3" />
            <option name="ALIGN_EXTENDS_WITH" value="3" />
            <option name="CALL_PARAMETERS_NEW_LINE_AFTER_LPAREN" value="2" />
            <option name="TRAILING_COMMA_MODE" value="TRAILING_COMMA_ADD_WHEN_MULTILINE" />
            <option name="MARGIN_CHAR" value="#" />
            <option name="MULTI_LINE_STRING_MARGIN_INDENT" value="4" />
            <option name="TYPE_ANNOTATION_EXCLUDE_MEMBER_OF">
              <set>
                <option value="scala.App" />
                <option value="com.example.Main" />
              </set>
            </option>
            <option name="alwaysUsedImports">
              <array>
                <option value="cats.implicits._" />
              </array>
            </option>
            <option name="importLayout">
              <array>
                <option value="java" />
                <option value="_______ blank line _______" />
                <option value="all other imports" />
              </array>
            </option>
            <option name="importsWithPrefix">
              <array />
            </option>
            <option name="sortAsScalastyle" value="true" />
          </ScalaCodeStyleSettings>
          <codeStyleSettings language="Scala">
            <option name="KEEP_LINE_BREAKS" value="false" />
            <indentOptions>
              <option name="INDENT_SIZE" value="4" />
            </indentOptions>
          </codeStyleSettings>
        </value>
        """;

    private static CodeStyleSettings load(String xml) throws Exception {
        CodeStyleSettings settings = new CodeStyleSettings();
        settings.loadState(CodeStyleXml.readScheme(JDOMUtil.load(new StringReader(xml))));
        return settings;
    }

    @Test
    public void oldSettingsAreRead() throws Exception {
        CodeStyleSettings settings = load(OLD_XML);
        ScalaCodeStyleSettings scala = ScalaCodeStyleSettings.of(settings);
        assertThat(scala.USE_SCALAFMT_FORMATTER()).isTrue();
        assertThat(scala.SCALAFMT_CONFIG_PATH()).isEqualTo("conf/my.conf");
        assertThat(scala.METHOD_BRACE_FORCE()).isEqualTo(ForceBraces.Always.intValue());
        assertThat(scala.ALIGN_EXTENDS_WITH()).isEqualTo(ScalaCodeStyle.ALIGN_TO_EXTENDS);
        assertThat(scala.CALL_PARAMETERS_NEW_LINE_AFTER_LPAREN()).isEqualTo(ScalaCodeStyle.NEW_LINE_FOR_MULTIPLE_ARGUMENTS);
        assertThat(scala.TRAILING_COMMA_MODE()).isEqualTo(ScalaCodeStyle.TrailingCommaMode.TRAILING_COMMA_ADD_WHEN_MULTILINE);
        assertThat(scala.getMarginChar()).isEqualTo('#');
        assertThat(scala.MULTILINE_STRING_MARGIN_INDENT()).isEqualTo(4);
        assertThat(scala.TYPE_ANNOTATION_EXCLUDE_MEMBER_OF()).containsExactlyInAnyOrder("scala.App", "com.example.Main");
        assertThat(scala.getAlwaysUsedImports()).containsExactly("cats.implicits._");
        assertThat(scala.getImportLayout()).containsExactly("java", ScalaCodeStyle.BLANK_LINE, ScalaCodeStyle.ALL_OTHER_IMPORTS);
        assertThat(scala.getImportsWithPrefix()).as("made empty").isEmpty();
        assertThat(scala.isSortAsScalastyle()).isTrue();
        assertThat(scala.isAddFullQualifiedImports()).as("the default").isTrue();

        CodeStyleValues values = ScalaCodeStyle.of(settings);
        assertThat(values.get(StandardCodeStyle.KEEP_LINE_BREAKS)).isFalse();
        assertThat(values.get(StandardCodeStyle.INDENT_SIZE)).isEqualTo(4);
        assertThat(values.get(StandardCodeStyle.CONTINUATION_INDENT_SIZE)).as("a default of scala").isEqualTo(2);

        CodeStyleSchemeState state = settings.getState();
        assertThat(state.xml).as("nothing is left as xml").isNull();
        CodeStyleSettings again = new CodeStyleSettings();
        again.loadState(state);
        assertThat(again.getState()).isEqualTo(state);
        assertThat(ScalaCodeStyle.of(again).isSame(values)).isTrue();
    }

    @Test
    public void nothingIsWrittenForDefaults() {
        CodeStyleSchemeState state = new CodeStyleSettings().getState();
        assertThat(state.getGroup("ScalaCodeStyleSettings")).isNull();
        assertThat(state.getLanguage("Scala")).isNull();
    }

    @Test
    public void patternsOfImports() {
        CodeStyleSettings settings = new CodeStyleSettings();
        ScalaCodeStyleSettings scala = ScalaCodeStyleSettings.of(settings);
        assertThat(scala.hasImportWithPrefix("java.util.ArrayList")).isTrue();
        assertThat(scala.hasImportWithPrefix("scala.collection.mutable.Set")).isTrue();
        assertThat(scala.hasImportWithPrefix("scala.collection.mutable.ListBuffer")).as("excluded").isFalse();
        assertThat(scala.isAlwaysUsedImport("cats.implicits._")).isFalse();
    }

    /**
     * A project shared with IntelliJ IDEA has these in its {@code .editorconfig}.
     */
    @Test
    public void namesOfIntellijIdea() {
        CodeStyleDescription description = CodeStyleDescription.forLanguage(ScalaLanguage.INSTANCE);
        assertThat(description.getExternalId()).isEqualTo("scala");
        assertExternalName(description, "align_if_else", ScalaCodeStyle.ALIGN_IF_ELSE);
        assertExternalName(description, "method_brace_force", ScalaCodeStyle.METHOD_BRACE_FORCE);
        assertExternalName(description, "sd_align_parameters_comments", ScalaCodeStyle.SD_ALIGN_PARAMETERS_COMMENTS);
        assertExternalName(description, "keep_line_breaks", StandardCodeStyle.KEEP_LINE_BREAKS);
    }

    private static void assertExternalName(CodeStyleDescription description, String name, CodeStyleProperty<?> property) {
        assertThat(description.findByExternalName(name)).as(name).isSameAs(property);
    }
}
