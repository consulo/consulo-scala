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
import consulo.application.WriteAction;
import consulo.application.internal.TransferredWriteActionService;
import consulo.document.Document;
import consulo.it.CodeInsightTestFixture;
import consulo.language.codeStyle.CodeStyleManager;
import consulo.language.codeStyle.CodeStyleSettings;
import consulo.language.codeStyle.CodeStyleSettingsManager;
import consulo.language.psi.PsiDocumentManager;
import consulo.language.psi.PsiFile;
import consulo.project.Project;
import consulo.undoRedo.CommandProcessor;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Changes a Scala file with given code style settings.
 *
 * @author VISTALL
 * @since 2026-12-27
 */
final class ScalaFormatting {
    private static int ourFileCount;

    private ScalaFormatting() {
    }

    static String format(CodeInsightTestFixture fixture, String text, CodeStyleSettings settings) throws Exception {
        return change(
            fixture,
            text,
            settings,
            file -> CodeStyleManager.getInstance(file.getProject()).reformatText(file, 0, file.getTextLength())
        );
    }

    static String change(CodeInsightTestFixture fixture, String text, @Nullable CodeStyleSettings settings, Consumer<PsiFile> action)
        throws Exception {
        Project project = fixture.getProject();
        PsiFile file = fixture.addFileToProject("src/f" + ourFileCount++ + "/Dune.scala", text);

        CodeStyleSettingsManager manager = CodeStyleSettingsManager.getInstance(project);
        if (settings != null) {
            manager.setTemporarySettings(settings);
        }
        try {
            WriteAction.run(() -> project.getApplication()
                .getInstance(TransferredWriteActionService.class)
                .runOnEdtWithTransferredWriteActionAndWait(
                    () -> CommandProcessor.getInstance().newCommand().project(project).run(() -> action.accept(file))
                ));
        }
        finally {
            manager.dropTemporarySettings();
        }
        return ReadAction.compute(() -> {
            Document document = PsiDocumentManager.getInstance(project).getDocument(file);
            return document.getText();
        });
    }
}
