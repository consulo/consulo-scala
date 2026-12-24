package org.jetbrains.plugins.scala.lang.refactoring.changeSignature

import consulo.project.Project
import consulo.language.editor.refactoring.changeSignature.ChangeSignatureProcessorBase
import consulo.usage.UsageInfo
import org.jetbrains.plugins.scala.lang.refactoring.changeSignature.changeInfo.ScalaChangeInfo

final class ScalaChangeSignatureProcessor(changeInfo: ScalaChangeInfo)
                                         (implicit project: Project)
        extends ChangeSignatureProcessorBase(project, changeInfo) {

  override def performRefactoring(usages: Array[UsageInfo]): Unit = {
    changeInfo.newParams.flatten.zipWithIndex.foreach {
      case (p, idx) =>
        p.defaultForJava = changeInfo.defaultParameterForJava(p, idx)
    }

    super.performRefactoring(usages)
  }
}
