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

import consulo.application.ReadAction;
import consulo.it.AllowLogError;
import consulo.it.CodeInsightTestFixture;
import consulo.it.HeadlessProjectExtension;
import consulo.language.codeStyle.CodeStyleSettings;
import consulo.language.codeStyle.impl.internal.ui.CodeStylePreview;
import consulo.language.codeStyle.property.CodeStyleValues;
import consulo.language.codeStyle.property.StandardCodeStyle;
import org.jetbrains.plugins.scala.api.ScalaFileType;
import org.jetbrains.plugins.scala.api.ScalaLanguage;
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyle;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The files have a text and, below a line, the same text as it has to be formatted.
 *
 * @author VISTALL
 * @since 2026-12-27
 */
@ExtendWith(HeadlessProjectExtension.class)
public class ScalaFormatterTest {
    private static final Path TEST_DATA = Path.of("testdata", "formatter");

    /**
     * The samples the pages of the settings show.
     */
    private static final Path SAMPLES =
        Path.of("..", "scala-api", "src", "main", "resources", "LOCALIZE-LIB", "en_US", "consulo.scala.ScalaCodeStyleLocalize", "codeStyle");

    private static final Pattern SCALADOC_2_FILES = Pattern.compile("scalaDocData/.*|data/spacing/scalaDocData\\.test");
    private static final String UNCHANGED = "<unchanged>";
    private static final String MULTILINE_STRINGS = "multiLineStringData";
    private static final String MULTILINE_STRINGS_WITH_ALIGNED_QUOTES = "multiLineStringDataAlignQuotes";

    static Stream<String> files() throws IOException {
        try (Stream<Path> files = Files.walk(TEST_DATA)) {
            return files.filter(Files::isRegularFile)
                .map(file -> TEST_DATA.relativize(file).toString().replace('\\', '/'))
                .sorted()
                .toList()
                .stream();
        }
    }

    @ParameterizedTest
    @MethodSource("files")
    // default injections of plugins which are not on the class path of the tests
    @AllowLogError("consulo.language.inject.advanced.Configuration")
    public void format(String path, CodeInsightTestFixture fixture) throws Exception {
        CodeStyleSettings settings = new CodeStyleSettings();
        CodeStyleValues values = ScalaCodeStyle.of(settings);
        String directory = path.substring(0, path.indexOf('/'));
        values.set(ScalaCodeStyle.USE_SCALADOC2_FORMATTING, SCALADOC_2_FILES.matcher(path).matches());
        if (directory.equals(MULTILINE_STRINGS) || directory.equals(MULTILINE_STRINGS_WITH_ALIGNED_QUOTES)) {
            values.set(StandardCodeStyle.ALIGN_MULTILINE_BINARY_OPERATION, true);
            values.set(ScalaCodeStyle.MULTILINE_STRING_MARGIN_INDENT, 3);
            values.set(
                ScalaCodeStyle.MULTILINE_STRING_ALIGN_DANGLING_CLOSING_QUOTES,
                directory.equals(MULTILINE_STRINGS_WITH_ALIGNED_QUOTES)
            );
        }

        String[] texts = Files.readString(TEST_DATA.resolve(path)).replace("\r", "").split("(?m)^-{5,}\n");
        assertThat(texts).hasSize(2);
        String expected = texts[1].strip().equals(UNCHANGED) ? texts[0] : texts[1];
        assertThat(ScalaFormatting.format(fixture, texts[0].stripTrailing(), settings).strip()).isEqualTo(expected.strip());
    }

    /**
     * The settings format their samples off the UI thread, under a read action.
     */
    @ParameterizedTest
    @ValueSource(strings = {"indents", "spaces", "wrapping", "blankLines", "scaladoc"})
    @AllowLogError("consulo.language.inject.advanced.Configuration")
    public void formatSampleOfSettings(String name, CodeInsightTestFixture fixture) throws Exception {
        CodeStyleSettings settings = new CodeStyleSettings();
        ScalaCodeStyle.of(settings).set(ScalaCodeStyle.SD_BLANK_LINE_BETWEEN_PARAMETERS, true);
        String sample = Files.readString(SAMPLES.resolve(name + ".scala"));
        String text = CompletableFuture.supplyAsync(() -> ReadAction.compute(() -> CodeStylePreview.format(
            fixture.getProject(),
            ScalaFileType.INSTANCE,
            sample,
            settings,
            ScalaLanguage.INSTANCE
        ))).get(1, TimeUnit.MINUTES);
        assertThat(text.replaceAll("[\\s*]", "")).isEqualTo(sample.replaceAll("[\\s*]", ""));
    }
}
