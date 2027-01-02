package org.jetbrains.plugins.scala.codeInsight.intention.types

import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.Language
import consulo.language.editor.intention.ElementIntentionTool
import consulo.language.editor.intention.IntentionContext
import consulo.language.editor.intention.IntentionExample
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.annotation.component.ExtensionImpl

import consulo.localize.LocalizeValue
import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInspection.methodSignature.quickfix
import org.jetbrains.plugins.scala.extensions.{IteratorExt, PsiElementExt}
import org.jetbrains.plugins.scala.lang.psi.api.statements.ScFunctionDefinition
import org.jetbrains.plugins.scala.project.ProjectContext
import org.jetbrains.plugins.scala.util.IntentionAvailabilityChecker

@ExtensionImpl
class AddUnitTypeAnnotationIntention extends ElementIntentionTool {
  import AddUnitTypeAnnotationIntention._

  override def getId: String = "scala.AddUnitTypeAnnotationIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupType())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.addUnitTypeAnnotationDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.addUnitTypeAnnotationBefore(), ScalaIntentionLocalize.addUnitTypeAnnotationAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(FamilyName)

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    if (getFixName(context, element) == null) return

    findDefinition(element).foreach { definition =>
      import quickfix._
      implicit val context: ProjectContext = project

      removeAssignment(definition)
      removeTypeElement(definition)
      addUnitTypeElement(definition)
    }
  }

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue = element match {
    case null => null
    case _ if IntentionAvailabilityChecker.checkIntention(this, element)
      && findDefinition(element).isDefined =>
      LocalizeValue.of(ScalaBundle.message("intention.type.annotation.function.add.text"))
    case _ => null
  }
}

object AddUnitTypeAnnotationIntention {

  private[types] val FamilyName = ScalaBundle.message("intention.add.explicit.unit.type.annotation")

  private def findDefinition(element: PsiElement) = for {
    definition <- element.parentsInFile.findByType[ScFunctionDefinition]
    if !definition.hasAssign
    body <- definition.body
    if !body.isAncestorOf(element)
  } yield definition
}
