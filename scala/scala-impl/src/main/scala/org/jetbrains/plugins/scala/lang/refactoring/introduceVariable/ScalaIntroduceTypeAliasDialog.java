package org.jetbrains.plugins.scala.lang.refactoring.introduceVariable;

import consulo.logging.Logger;
import consulo.util.lang.ControlFlowException;
import consulo.util.lang.StringUtil;

import consulo.language.psi.PsiDirectory;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.ui.CheckBox;
import consulo.ui.ComboBox;
import consulo.ui.Label;
import consulo.ui.TextBox;
import consulo.ui.TextBoxWithHistory;
import consulo.ui.UIAccess;
import consulo.ui.annotation.RequiredUIAccess;
import consulo.ui.ex.awt.DialogWrapper;
import consulo.ui.ex.awtUnsafe.TargetAWT;
import consulo.ui.layout.VerticalLayout;
import consulo.ui.util.FormBuilder;
import org.jspecify.annotations.Nullable;
import org.jetbrains.plugins.scala.ScalaBundle;
import org.jetbrains.plugins.scala.lang.psi.api.base.types.ScTypeElement;
import org.jetbrains.plugins.scala.lang.psi.api.base.types.ScTypeElement$;
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.ScClass;
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.ScTrait;
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.ScTypeDefinition;
import org.jetbrains.plugins.scala.lang.refactoring.util.*;
import scala.Tuple2;

import javax.swing.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import org.jetbrains.plugins.scala.lang.refactoring.ScalaNamesValidator$;

public class ScalaIntroduceTypeAliasDialog extends DialogWrapper implements NamedDialog {
    private VerticalLayout contentPane;
    private TextBoxWithHistory myNameTextBox;
    private ComboBox<ScopeItem> myScopeCombobox;
    private CheckBox myCbReplaceAllOccurences;
    private TextBox myTypeTextField;
    private CheckBox myReplaceCompanionObjectOcc;
    private CheckBox myReplaceInInheritors;

    private Project project;
    private ScTypeElement myTypeElement;
    private static final Logger LOG = Logger.getInstance(ScalaIntroduceTypeAliasDialog.class);

    private ConflictsReporter conflictsReporter;
    private ScopeItem currentScope;
    private Map<ScopeItem, Tuple2<ScTypeElement[], ScalaTypeValidator[]>> inheritanceDataMap;

    private static final String REFACTORING_NAME = ScalaBundle.message("introduce.type.alias.title");

    @RequiredUIAccess
    public ScalaIntroduceTypeAliasDialog(Project project,
                                         ScTypeElement myTypeElement,
                                         ScopeItem[] possibleScopes,
                                         ScopeItem mainScope,
                                         ConflictsReporter conflictReporter) {
        super(project, true);
        this.project = project;
        this.myTypeElement = myTypeElement;
        this.currentScope = mainScope;
        this.conflictsReporter = conflictReporter;
        this.inheritanceDataMap = new HashMap<ScopeItem, Tuple2<ScTypeElement[], ScalaTypeValidator[]>>();

        createUI(possibleScopes, mainScope);

        setModal(true);
        setTitle(REFACTORING_NAME);
        init();
        setUpDialog(currentScope);
        updateOkStatus();
    }

    @RequiredUIAccess
    private void createUI(ScopeItem[] possibleScopes, ScopeItem mainScope) {
        myTypeTextField = TextBox.create(ScTypeElement$.MODULE$.calcType(myTypeElement).toString());
        myTypeTextField.setEnabled(false);
        Label typeLabel = Label.create(LocalizeValue.localizeTODO("Type:"));
        typeLabel.setTarget(myTypeTextField);

        myNameTextBox = TextBoxWithHistory.create();
        myNameTextBox.addValueListener(e -> updateOkStatus());
        Label nameLabel = Label.create(LocalizeValue.localizeTODO("&Name:"));
        nameLabel.setTarget(myNameTextBox);

        myScopeCombobox = ComboBox.create(Arrays.asList(possibleScopes));
        myScopeCombobox.setTextRenderer(item -> item == null ? LocalizeValue.empty() : LocalizeValue.of(item.toString()));
        if (mainScope != null) {
            myScopeCombobox.setValue(mainScope, false);
        } else if (possibleScopes.length > 0) {
            myScopeCombobox.setValue(possibleScopes[0], false);
            currentScope = possibleScopes[0];
        }
        updateNameComboBox(currentScope.availableNames());
        myScopeCombobox.addValueListener(e -> {
            ScopeItem item = e.getValue();
            if (item != null) {
                currentScope = item;
                setUpOccurrences(item);
                updateNameComboBox(item.availableNames());
            }
        });

        myCbReplaceAllOccurences = CheckBox.create(LocalizeValue.localizeTODO("Replace &all occurrences"));
        myReplaceInInheritors = CheckBox.create(LocalizeValue.localizeTODO("Replace occurences in class inheritors"));
        myReplaceCompanionObjectOcc = CheckBox.create(LocalizeValue.localizeTODO("Replace occurrences available from companion class"));

        contentPane = VerticalLayout.create();
        contentPane.add(FormBuilder.create()
                .addLabeled(typeLabel, myTypeTextField)
                .addLabeled(nameLabel, myNameTextBox)
                .addLabeled(LocalizeValue.localizeTODO("Scope "), myScopeCombobox)
                .build());
        contentPane.add(myCbReplaceAllOccurences);
        contentPane.add(myReplaceInInheritors);
        contentPane.add(myReplaceCompanionObjectOcc);
    }

    @Override
    @RequiredUIAccess
    protected void doOKAction() {
        // the conflicts are asked in dialogs of their own; this one closes once the user goes on
        UIAccess uiAccess = UIAccess.current();
        CompletableFuture<Boolean> inherited = currentScope instanceof SimpleScopeItem simpleScopeItem
            ? handleInheritedClasses(simpleScopeItem)
            : CompletableFuture.completedFuture(Boolean.TRUE);
        inherited.whenCompleteAsync((noConflict, error) -> {
            try {
                if (error != null) {
                    throw error;
                }
                if (Boolean.TRUE.equals(noConflict)) {
                    checkScopeAndClose(uiAccess);
                }
            }
            catch (Throwable e) {
                logFailure(e);
            }
        }, uiAccess);
    }

    @RequiredUIAccess
    private void checkScopeAndClose(UIAccess uiAccess) {
        ScopeItem newScope = currentScope;

        ScalaValidator validator = null;
        if (currentScope instanceof PackageScopeItem packageScopeItem) {
            currentScope = ScopeSuggester.handleOnePackage(myTypeElement, packageScopeItem.name(),
                    (PsiDirectory) packageScopeItem.fileEncloser(), conflictsReporter, myTypeElement.getProject(),
                    isReplaceAllOccurrences(), getEnteredName());

            validator = ((PackageScopeItem) currentScope).validator();
        } else if (currentScope instanceof SimpleScopeItem) {
            validator = ((SimpleScopeItem) currentScope).typeValidator();
        }

        if (validator == null) {
            super.doOKAction();
            return;
        }
        isOK(validator).whenCompleteAsync((ok, error) -> {
            if (error != null) {
                logFailure(error);
            }
            if (!Boolean.TRUE.equals(ok)) {
                currentScope = newScope;
                return;
            }
            super.doOKAction();
        }, uiAccess);
    }

    private static void logFailure(Throwable error) {
        if (!ControlFlowException.isControlFlow(error)) {
            LOG.error(error);
        }
    }

    @Override
    public JComponent getPreferredFocusedComponent() {
        return (JComponent) TargetAWT.to(myNameTextBox);
    }

    @RequiredUIAccess
    private void updateNameComboBox(Set<String> possibleNames) {
        List<String> names = new ArrayList<>(possibleNames);
        myNameTextBox.setHistory(names);
        myNameTextBox.setValue(names.isEmpty() ? "" : names.get(0));
    }

    @RequiredUIAccess
    private void setUpOccurrences(ScopeItem item) {
        setUpCompanionObjOcc(item);
        setUpReplaceInInheritors(item);

        myCbReplaceAllOccurences.setValue(false);
        if (item instanceof PackageScopeItem) {
            myCbReplaceAllOccurences.setEnabled(true);
            myCbReplaceAllOccurences.setLabelText(LocalizeValue.of(ScalaBundle.message("replace.all.occurrences")));
        } else if (item instanceof SimpleScopeItem simpleScopeItem) {
            int occurrencesCount = simpleScopeItem.usualOccurrences().length;
            if (occurrencesCount > 1) {
                myCbReplaceAllOccurences.setEnabled(true);
                myCbReplaceAllOccurences.setValue(true);
                myCbReplaceAllOccurences.setLabelText(LocalizeValue.of(ScalaBundle.message("replace.all.x.occurrences", occurrencesCount)));
            } else {
                myCbReplaceAllOccurences.setEnabled(false);
            }
        }
    }

    @RequiredUIAccess
    private void setUpCompanionObjOcc(ScopeItem item) {
        myReplaceCompanionObjectOcc.setValue(false);
        if (item instanceof SimpleScopeItem simpleScopeItem) {
            int companionObjOccCount = simpleScopeItem.occurrencesInCompanion().length;
            if (companionObjOccCount > 0) {
                myReplaceCompanionObjectOcc.setEnabled(true);
                String compObjectOccurrences = companionObjOccCount == 1 ? ScalaBundle.message("1.occurrence") : ScalaBundle.message("multi.occurrences", companionObjOccCount);
                myReplaceCompanionObjectOcc.setLabelText(LocalizeValue.of(ScalaBundle.message("replace.occurrences.available.from.companion.class", compObjectOccurrences)));
            } else {
                myReplaceCompanionObjectOcc.setEnabled(false);
            }
        }
    }

    private void updateOkStatus() {
        String text = getEnteredName();
        setOKActionEnabled(ScalaNamesValidator$.MODULE$.isIdentifier(text));
    }

    @RequiredUIAccess
    private void setUpDialog(ScopeItem scopeItem) {
        setUpOccurrences(scopeItem);
    }

    @RequiredUIAccess
    private void setUpReplaceInInheritors(ScopeItem scope) {
        myReplaceInInheritors.setValue(false);
        myReplaceInInheritors.setEnabled(false);
        if (scope instanceof SimpleScopeItem simpleScopeItem) {
            if (simpleScopeItem.isClass() || simpleScopeItem.isTrait()) {
                myReplaceInInheritors.setEnabled(true);
            } else {
                myReplaceInInheritors.setEnabled(false);
            }
        }
    }

    @Override
    @Nullable
    protected JComponent createCenterPanel() {
        return (JComponent) TargetAWT.to(contentPane);
    }

    @Override
    public boolean isReplaceAllOccurrences() {
        return myCbReplaceAllOccurences.getValueOrError();
    }

    public boolean isReplaceOccurrenceIncompanionObject() {
        return myReplaceCompanionObjectOcc.getValueOrError();
    }

    public boolean isReplaceOccurrenceInInheritors() {
        return myReplaceInInheritors.getValueOrError();
    }


    @Override
    @Nullable
    public String getEnteredName() {
        String text = StringUtil.notNullize(myNameTextBox.getValue());
        return text != null && !text.isEmpty() ? text : null;
    }

    public ScopeItem getSelectedScope() {
        return currentScope;
    }

    /**
     * @return completes with false when the user stops at a conflict in an inheritor
     */
    @RequiredUIAccess
    private CompletableFuture<Boolean> handleInheritedClasses(SimpleScopeItem simpleScopeItem) {
        ScTypeDefinition classOrTrait = PsiTreeUtil.getParentOfType(simpleScopeItem.fileEncloser(), ScClass.class, ScTrait.class);

        if (myReplaceInInheritors.getValueOrError() && (classOrTrait != null)) {
            ScopeItem selectedScope = getSelectedScope();

            if (selectedScope == null) {
                return CompletableFuture.completedFuture(Boolean.TRUE);
            }

            Tuple2<ScTypeElement[], ScalaTypeValidator[]> inheritors;
            if (inheritanceDataMap.containsKey(selectedScope)) {
                inheritors = inheritanceDataMap.get(selectedScope);
            } else {
                inheritors = ScalaRefactoringUtil.getOccurrencesInInheritors(myTypeElement, classOrTrait);
                inheritanceDataMap.put(selectedScope, inheritors);
            }

            simpleScopeItem.setInheritedOccurrences(inheritors._1());

            // one question after another, stopping at the first one the user declines
            CompletableFuture<Boolean> result = CompletableFuture.completedFuture(Boolean.TRUE);
            for (ScalaTypeValidator validator : inheritors._2()) {
                result = result.thenCompose(ok -> ok ? isOK(validator) : CompletableFuture.completedFuture(Boolean.FALSE));
            }
            return result;
        }
        return CompletableFuture.completedFuture(Boolean.TRUE);
    }

    @RequiredUIAccess
    private CompletableFuture<Boolean> isOK(ScalaValidator validator) {
        return new ValidationReporter(project, conflictsReporter, validator).isOK(this);
    }
}
