package org.jetbrains.plugins.scala.conversion

import consulo.navigation.NavigationRunner
import consulo.annotation.component.ActionImpl
import consulo.annotation.component.ActionParentRef
import consulo.annotation.component.ActionRef

import consulo.language.codeStyle.CodeStyle
import consulo.language.codeStyle.property.StandardCodeStyle
import consulo.ui.ex.action.{AnAction, AnActionEvent, AnActionWithSyncUpdate}
import consulo.localize.LocalizeValue
import consulo.project.ui.notification.NotificationService
import consulo.util.lang.ControlFlowException
import consulo.project.Project
import consulo.virtualFileSystem.VirtualFile
import consulo.language.codeStyle.CodeStyleManager
import consulo.language.psi.{PsiDocumentManager, PsiElement, PsiFile}
import com.intellij.java.language.psi.PsiJavaFile
import org.jetbrains.plugins.scala.api.ScalaLanguage
import org.jetbrains.plugins.scala.conversion.ConvertJavaToScalaAction.convertToScalaFile
import org.jetbrains.plugins.scala.editor.DocumentExt
import org.jetbrains.plugins.scala.extensions.executeWriteActionCommand
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyle
import org.jetbrains.plugins.scala.project._
import org.jetbrains.plugins.scala.api.project._
import org.jetbrains.plugins.scala.rt.project._
import org.jetbrains.plugins.scala.shared.project._
import org.jetbrains.plugins.scala.util.ScalaNotificationGroups

@ActionImpl(id = "Scala.RenameJavaToScala", parents = Array(new ActionParentRef(value = new ActionRef(id = "RefactoringMenu")), new ActionParentRef(value = new ActionRef(id = "EditorTabPopupMenu"))))
class ConvertJavaToScalaAction extends AnAction(
  LocalizeValue.of(ScalaConversionBundle.message("convert.java.to.scala.action.text")),
  LocalizeValue.of(ScalaConversionBundle.message("convert.java.to.scala.action.description"))
) with AnActionWithSyncUpdate {

  override def update(e: AnActionEvent): Unit = {
    val presentation = e.getPresentation

    try {
      val elements = getElementsFromContext(e)
      val allElementsOkForConversion = elements.forall(isElementOkForConversion)
      presentation.setEnabledAndVisible(allElementsOkForConversion)
    }
    catch {
      case c: ControlFlowException =>
        throw c
      case _: Exception =>
        presentation.setEnabledAndVisible(false)
    }
  }

  private def isElementOkForConversion(element: PsiElement): Boolean =
    element.getContainingFile match {
      case javaFile: PsiJavaFile if javaFile.isInScalaModule =>
        val dir = javaFile.getContainingDirectory
        dir.isWritable
      case _ =>
        false
    }

  private def getElementsFromContext(e: AnActionEvent): Array[PsiElement] = {
    val elements = e.getData(PsiElement.KEY_OF_ARRAY)
    if (elements != null) elements else {
      val file = e.getData(PsiFile.KEY)
      if (file != null) Array(file)
      else Array.empty
    }
  }

  override def actionPerformed(e: AnActionEvent): Unit = {
    val elements = getElementsFromContext(e)
    for (element <- elements) {
      element.getContainingFile match {
        case javaFile: PsiJavaFile if javaFile.isInScalaModule =>
          val dir = javaFile.getContainingDirectory
          if (dir.isWritable) {
            executeWriteActionCommand(ScalaConversionBundle.message("convert.to.scala")) {
              val scalaFile = convertToScalaFile(javaFile)
              scalaFile.foreach(NavigationRunner.navigate(javaFile.getProject, _, true))
            }(using javaFile.getProject)
          }
        case _ =>
      }
    }
  }
}

object ConvertJavaToScalaAction {

  private[conversion]
  def convertToScalaFile(javaFile: PsiJavaFile): Option[PsiFile] = {
    val project = javaFile.getProject

    val directory = javaFile.getContainingDirectory
    val javaFilenameWithoutExtension = javaFile.getName.substring(0, javaFile.getName.length - 5)
    val scalaFileName: String = javaFilenameWithoutExtension + ".scala"

    val existingScalaFile: VirtualFile = directory.getVirtualFile.findChild(scalaFileName)
    if (existingScalaFile != null) {
      showFileAlreadyExistsNotification(project, scalaFileName)
      return None
    }

    val scalaFile = directory.createFile(scalaFileName)

    convertToScalaFile(javaFile, scalaFile)

    Some(scalaFile)
  }

  private[conversion]
  def convertToScalaFile(
    javaFile: PsiJavaFile,
    targetScalaFile: PsiFile
  ): Unit = {
    val project = javaFile.getProject
    val scalaFileText = JavaToScala.convertPsiToText(javaFile).trim
    updateDocumentTextAndCommit(targetScalaFile, scalaFileText)
    ConverterUtil.cleanCode(targetScalaFile, project, 0, targetScalaFile.getTextLength)
    withoutModifiedSettingsForConversion(project) {
      CodeStyleManager.getInstance(project).reformatText(targetScalaFile, 0, targetScalaFile.getTextLength)
    }
  }

  private def showFileAlreadyExistsNotification(project: Project, scalaFileName: String): Unit =
    NotificationService.getInstance
      .newError(ScalaNotificationGroups.javaToScalaConverter)
      .title(LocalizeValue.of(ScalaConversionBundle.message("cannot.create.file")))
      .content(LocalizeValue.of(ScalaConversionBundle.message("file.already.exists", scalaFileName)))
      .notify(project)

  private def updateDocumentTextAndCommit(scalaFile: PsiFile, convertedScalaText: String): Unit = {
    val project = scalaFile.getProject
    val document = PsiDocumentManager.getInstance(project).getDocument(scalaFile)
    document.insertString(0, convertedScalaText)
    document.commit(project)
  }

  private def withoutModifiedSettingsForConversion(project: Project)(body: => Unit): Unit = {
    val values = ScalaCodeStyle.of(CodeStyle.getSettings(project))
    val blankLines = Seq(
      StandardCodeStyle.KEEP_BLANK_LINES_IN_CODE,
      StandardCodeStyle.KEEP_BLANK_LINES_IN_DECLARATIONS,
      StandardCodeStyle.KEEP_BLANK_LINES_BEFORE_RBRACE
    )

    blankLines.foreach(values.`override`(_, Int.box(0)))
    values.`override`(ScalaCodeStyle.NEW_LINE_AFTER_CASE_CLAUSE_ARROW_WHEN_MULTILINE_BODY, Boolean.box(true))
    try {
      body
    } finally {
      blankLines.foreach(values.`override`(_, null))
      values.`override`(ScalaCodeStyle.NEW_LINE_AFTER_CASE_CLAUSE_ARROW_WHEN_MULTILINE_BODY, null)
    }
  }
}
