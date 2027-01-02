package org.jetbrains.plugins.scala.codeInsight.intention.expression

import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.Language
import consulo.language.editor.intention.ElementIntentionTool
import consulo.language.editor.intention.IntentionContext
import consulo.language.editor.intention.IntentionExample
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.localize.LocalizeValue

import consulo.annotation.component.ExtensionImpl

import consulo.codeEditor.Editor
import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInspection.typeChecking._
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScGenericCall, ScIf}

@ExtensionImpl
final class ReplaceTypeCheckWithMatchIntention extends ElementIntentionTool {
  import ReplaceTypeCheckWithMatchIntention.instanceOfCall
  import TypeCheckCanBeMatchInspection.replaceTypeCheckWithMatch

  override def getId: String = "scala.ReplaceTypeCheckWithMatchIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupExpressions())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.replaceTypeCheckWithMatchDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.replaceTypeCheckWithMatchBefore(), ScalaIntentionLocalize.replaceTypeCheckWithMatchAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.replace.type.check.with.pattern.matching"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) getName else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean =
    instanceOfCall(element).exists { case (iioCall, _) =>
      val offset = editor.getCaretModel.getOffset

      val range = iioCall.getTextRange
      offset >= range.getStartOffset && offset <= range.getEndOffset
    }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    instanceOfCall(element).foreach { case (iioCall, ifStmt) =>
      replaceTypeCheckWithMatch(iioCall, ifStmt, onlyFirst = false)(using project)
    }
  }
}

object ReplaceTypeCheckWithMatchIntention {

  import TypeCheckCanBeMatchInspection.findIsInstanceOfCalls

  private def instanceOfCall(element: PsiElement): Option[(ScGenericCall, ScIf)] =
    for {
      case IsInstanceOfCall(iioCall) <- element.parentOfType(classOf[ScGenericCall], strict = false)
      ifStmt <- iioCall.parentOfType(classOf[ScIf])
      condition <- ifStmt.condition
      if findIsInstanceOfCalls(condition).contains(iioCall)
    } yield (iioCall, ifStmt)
}
