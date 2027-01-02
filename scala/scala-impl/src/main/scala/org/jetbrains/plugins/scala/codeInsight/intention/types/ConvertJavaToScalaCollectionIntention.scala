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
import consulo.language.psi.scope.GlobalSearchScope
import com.intellij.java.language.psi.{JavaPsiFacade, PsiClass}
import org.jetbrains.plugins.scala.ScalaBundle

/**
 * Converts expression representing java collection to
 * scala equivalent using [[scala.collection.JavaConverters]] before Scala 2.13
 * and [[scala.jdk.CollectionConverters]] since Scala 2.13
 */
@ExtensionImpl
class ConvertJavaToScalaCollectionIntention extends BaseJavaConvertersIntention("asScala") {
  override def getId: String = "scala.ConvertJavaToScalaCollectionIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupType())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.convertJavaToScalaCollectionDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.convertJavaToScalaCollectionBefore(), ScalaIntentionLocalize.convertJavaToScalaCollectionAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ConvertJavaToScalaCollectionIntention.getFamilyName)

  override protected def fixText: LocalizeValue = LocalizeValue.of(ScalaBundle.message("convert.java.to.scala.collection.hint"))

  override def targetCollections(project: Project, scope: GlobalSearchScope): Set[PsiClass] = {
    val facade = JavaPsiFacade.getInstance(project)
    Set(
      "java.lang.Iterable",
      "java.util.Iterator",
      "java.util.Collection",
      "java.util.Dictionary",
      "java.util.Map"
    ).flatMap(fqn => Option(facade.findClass(fqn, scope)))
  }

  @SafeFieldForPreview
  override val alreadyConvertedPrefixes: Set[String] = Set("scala.collection")
}

object ConvertJavaToScalaCollectionIntention {
  def getFamilyName: String = ScalaBundle.message("convert.java.to.scala.collection.name")
}
