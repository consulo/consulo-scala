package org.jetbrains.plugins.scala.settings;

import consulo.language.editor.wolfAnalyzer.WolfTheProblemSolver;
import consulo.project.Project;
import consulo.virtualFileSystem.VirtualFile;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public class ProblemSolverUtils {
    // TODO Extend IDEA API by adding clearProblems() to the WolfTheProblemSolver interface
    public static void clearProblemsIn(Project project) {
        WolfTheProblemSolver wolf = WolfTheProblemSolver.getInstance(project);

        for (VirtualFile file : getFilesWithProblems(project)) {
            wolf.clearProblems(file);
        }
    }

    public static void clearAllProblemsFromExternalSource(Project project, Object source) {
        WolfTheProblemSolver wolf = WolfTheProblemSolver.getInstance(project);

        for (VirtualFile file : getFilesWithProblems(project)) {
            // upstream: wolf.clearProblemsFromExternalSource(file, source), Consulo has no problem sources
            wolf.clearProblems(file);
        }
    }

    private static List<VirtualFile> getFilesWithProblems(Project project) {
        WolfTheProblemSolver wolf = WolfTheProblemSolver.getInstance(project);

        ValueAccumulator<VirtualFile> accumulator = new ValueAccumulator<>();
        // Using Condition only for the side-effect
        wolf.hasProblemFilesBeneath(accumulator);
        return accumulator.getValues();
    }

    private static class ValueAccumulator<T> implements Predicate<T> {
        private final List<T> myValues = new ArrayList<>();

        @Override
        public boolean test(T value) {
            myValues.add(value);
            return false;
        }

        List<T> getValues() {
            return myValues;
        }
    }
}
