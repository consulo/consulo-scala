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

import consulo.language.codeStyle.property.CodeStyleField;
import consulo.localize.LocalizeValue;
import consulo.platform.base.icon.PlatformIconGroup;
import consulo.scala.localize.ScalaCodeStyleLocalize;
import consulo.ui.Component;
import consulo.ui.InputBoxBuilder;
import consulo.ui.InputProblem;
import consulo.ui.ListBox;
import consulo.ui.annotation.RequiredUIAccess;
import consulo.ui.ex.action.AnActionEvent;
import consulo.ui.ex.action.DumbAwareAction;
import consulo.ui.ex.toolbar.AddAction;
import consulo.ui.ex.toolbar.DownMoveAction;
import consulo.ui.ex.toolbar.EditAction;
import consulo.ui.ex.toolbar.RemoveAction;
import consulo.ui.ex.toolbar.ToolbarDecoratorBuilder;
import consulo.ui.ex.toolbar.ToolbarDecoratorBuilderFactory;
import consulo.ui.ex.toolbar.UpMoveAction;
import consulo.ui.layout.LabeledLayout;
import consulo.ui.layout.LabeledLayoutStyle;
import consulo.ui.model.FlatDataModel;
import consulo.ui.model.MutableFlatDataModel;
import org.jetbrains.plugins.scala.settings.ScalaProjectSettingsUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Shows patterns of imports, or the packages of the import layout.
 *
 * @author VISTALL
 * @since 2026-12-27
 */
final class ImportListField implements CodeStyleField<List<String>> {
    /**
     * A row of the list. Blank lines are equal, so the rows are told apart by identity.
     */
    private static final class Row {
        private final String myText;

        private Row(String text) {
            myText = text;
        }

        private boolean isSpecial() {
            return ScalaCodeStyle.BLANK_LINE.equals(myText) || isAlwaysThere();
        }

        private boolean isAlwaysThere() {
            return ScalaCodeStyle.ALL_OTHER_IMPORTS.equals(myText) || ScalaCodeStyle.BASE_PACKAGE_IMPORTS.equals(myText);
        }
    }

    private final boolean myLayout;
    private final Consumer<List<String>> myOnChange;
    private final MutableFlatDataModel<Row> myRows = FlatDataModel.of(List.of());
    private final ListBox<Row> myListBox;
    private final Component myComponent;

    /**
     * @param isLayout whether these are packages in the order of the imports, the list is sorted by itself otherwise
     */
    @RequiredUIAccess
    ImportListField(LocalizeValue title, boolean isLayout, Consumer<List<String>> onChange) {
        myLayout = isLayout;
        myOnChange = onChange;

        myListBox = ListBox.create(myRows);
        myListBox.setVisibleRowCount(isLayout ? 10 : 6);
        myListBox.setRenderer((presentation, item) -> {
            Row row = item.getValue();
            if (row != null) {
                presentation.append(getText(row));
            }
        });
        myListBox.addDoubleClickListener(event -> {
            Row row = myListBox.getValue();
            if (row != null) {
                edit(row);
            }
        });

        ToolbarDecoratorBuilder<Row> builder = ToolbarDecoratorBuilderFactory.getInstance()
            .create(myListBox)
            .addOrReplaceAction(new AddAction<Row>() {
                @Override
                @RequiredUIAccess
                protected void doAdd(AnActionEvent e) {
                    enter("", ImportListField.this::insert);
                }
            })
            .addOrReplaceAction(new RemoveAction<Row>() {
                @Override
                @RequiredUIAccess
                protected void doRemove(Row row, AnActionEvent e) {
                    if (!row.isAlwaysThere()) {
                        myRows.remove(row);
                        fireChanged();
                    }
                }
            })
            .addOrReplaceAction(new EditAction<Row>() {
                @Override
                @RequiredUIAccess
                protected void doEdit(Row row, AnActionEvent e) {
                    edit(row);
                }
            });
        if (isLayout) {
            builder.addOrReplaceAction(new UpMoveAction<Row>() {
                    @Override
                    @RequiredUIAccess
                    protected void doUp(Row row, AnActionEvent e) {
                        move(row, -1);
                    }
                })
                .addOrReplaceAction(new DownMoveAction<Row>() {
                    @Override
                    @RequiredUIAccess
                    protected void doDown(Row row, AnActionEvent e) {
                        move(row, 1);
                    }
                })
                .addExtraAction(DumbAwareAction.create(
                    ScalaCodeStyleLocalize.actionAddBlankLine(),
                    LocalizeValue.empty(),
                    PlatformIconGroup.actionsSearchnewline(),
                    event -> insert(ScalaCodeStyle.BLANK_LINE)
                ));
        }
        else {
            builder.disableAction(UpMoveAction.class).disableAction(DownMoveAction.class);
        }
        myComponent = LabeledLayout.create(title, builder.build(), LabeledLayoutStyle.NO_INDENT);
    }

    private static LocalizeValue getText(Row row) {
        return switch (row.myText) {
            case ScalaCodeStyle.BLANK_LINE -> ScalaCodeStyleLocalize.importsBlankLine();
            case ScalaCodeStyle.BASE_PACKAGE_IMPORTS -> ScalaCodeStyleLocalize.importsBasePackage();
            case ScalaCodeStyle.ALL_OTHER_IMPORTS -> ScalaCodeStyleLocalize.importsAllOther();
            default -> LocalizeValue.of(row.myText);
        };
    }

    @Override
    @RequiredUIAccess
    public Component getComponent() {
        return myComponent;
    }

    @Override
    @RequiredUIAccess
    public void setValue(List<String> value) {
        if (!value.equals(getValue())) {
            myRows.replaceAll(value.stream().map(Row::new).toList());
        }
    }

    private List<String> getValue() {
        List<String> texts = new ArrayList<>();
        for (Row row : myRows) {
            texts.add(row.myText);
        }
        return texts;
    }

    @RequiredUIAccess
    private void edit(Row row) {
        if (!row.isSpecial()) {
            enter(row.myText, text -> replace(row, text));
        }
    }

    @RequiredUIAccess
    private void enter(String initialText, @RequiredUIAccess Consumer<String> onEntered) {
        InputBoxBuilder.text()
            .title(myLayout ? ScalaCodeStyleLocalize.titlePackage() : ScalaCodeStyleLocalize.titlePattern())
            .text(myLayout ? ScalaCodeStyleLocalize.labelPackage() : ScalaCodeStyleLocalize.labelPattern())
            .value(initialText)
            .validator(text -> isValid(text == null ? "" : text.trim())
                ? null
                : InputProblem.error(myLayout ? ScalaCodeStyleLocalize.packageInvalid() : ScalaCodeStyleLocalize.patternInvalid()))
            .showAsync(myListBox)
            .whenComplete((text, error) -> {
                if (error == null && text != null) {
                    onEntered.accept(text.trim());
                }
            });
    }

    private boolean isValid(String text) {
        return myLayout ? ScalaProjectSettingsUtil.isValidPackage(text, false) : ScalaProjectSettingsUtil.isValidPattern(text);
    }

    @RequiredUIAccess
    private void insert(String text) {
        Row row = new Row(text);
        if (myLayout) {
            Row selected = myListBox.getValue();
            myRows.add(row, selected == null ? myRows.getSize() : myRows.indexOf(selected) + 1);
        }
        else {
            List<String> texts = getValue();
            if (texts.contains(text)) {
                return;
            }
            int index = 0;
            while (index < texts.size() && texts.get(index).compareTo(text) < 0) {
                index++;
            }
            myRows.add(row, index);
        }
        myListBox.setValue(row);
        fireChanged();
    }

    @RequiredUIAccess
    private void replace(Row row, String text) {
        int index = myRows.indexOf(row);
        if (index < 0 || row.myText.equals(text)) {
            return;
        }

        myRows.remove(row);
        if (myLayout) {
            Row changed = new Row(text);
            myRows.add(changed, index);
            myListBox.setValue(changed);
            fireChanged();
        }
        else if (getValue().contains(text)) {
            fireChanged();
        }
        else {
            insert(text);
        }
    }

    @RequiredUIAccess
    private void move(Row row, int direction) {
        int index = myRows.indexOf(row) + direction;
        if (index >= 0 && index < myRows.getSize()) {
            myRows.remove(row);
            myRows.add(row, index);
            myListBox.setValue(row);
            fireChanged();
        }
    }

    private void fireChanged() {
        myOnChange.accept(getValue());
    }
}
