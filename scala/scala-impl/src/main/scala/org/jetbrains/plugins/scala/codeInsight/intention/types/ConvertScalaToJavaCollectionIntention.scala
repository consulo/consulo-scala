package org.jetbrains.plugins.scala.codeInsight.intention.types

import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.Language
import consulo.language.editor.intention.IntentionExample
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.localize.LocalizeValue

import consulo.annotation.component.ExtensionImpl

import consulo.language.editor.inspection.FileModifier.SafeFieldForPreview
import consulo.project.Project
import com.intellij.java.language.psi.PsiClass
import consulo.language.psi.scope.GlobalSearchScope
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiManager

/**
 * Converts expression representing scala collection to
 * java equivalent using [[scala.collection.JavaConverters]] before Scala 2.13
 * and [[scala.jdk.CollectionConverters]] since Scala 2.13
 */
@ExtensionImpl
class ConvertScalaToJavaCollectionIntention extends BaseJavaConvertersIntention("asJava") {
  override def getId: String = "scala.ConvertScalaToJavaCollectionIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupType())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.convertScalaToJavaCollectionDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.convertScalaToJavaCollectionBefore(), ScalaIntentionLocalize.convertScalaToJavaCollectionAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ConvertScalaToJavaCollectionIntention.getFamilyName)

  override protected def fixText: LocalizeValue = LocalizeValue.of(ScalaBundle.message("convert.scala.to.java.collection.hint"))

  override def targetCollections(project: Project, scope: GlobalSearchScope): Set[PsiClass] = {
    val manager = ScalaPsiManager.instance(project)
    Set(
      "scala.collection.Seq",
      "scala.collection.Set",
      "scala.collection.Map",
      "scala.collection.Iterator",
      "scala.collection.Iterable"
    ).flatMap(fqn => manager.getCachedClass(scope, fqn))
  }

  @SafeFieldForPreview
  override val alreadyConvertedPrefixes: Set[String] = Set("java.")
}

object ConvertScalaToJavaCollectionIntention {
  def getFamilyName: String = ScalaBundle.message("convert.scala.to.java.collection.name")
}
