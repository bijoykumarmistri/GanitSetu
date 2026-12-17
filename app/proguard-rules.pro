# GanitSetu ProGuard / R8 Rules

# Keep Kotlin Serialization runtime metadata
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Navigation Compose type-safe routes
-keep,includedescriptorclasses class com.ganitsetu.app.ui.navigation.**$$serializer { *; }
-keepclassmembers class com.ganitsetu.app.ui.navigation.** {
    *** Companion;
}
-keepclasseswithmembers class com.ganitsetu.app.ui.navigation.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Curriculum domain models and polymorphic LessonStep serializers
-keep,includedescriptorclasses class com.ganitsetu.app.data.model.**$$serializer { *; }
-keepclassmembers class com.ganitsetu.app.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.ganitsetu.app.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep enum com.ganitsetu.app.data.model.AcademicTier { *; }

# Keep Sankhya Pop Navigation routes & serialized enums
-keep,includedescriptorclasses class com.ganitsetu.app.game.ui.**$$serializer { *; }
-keepclassmembers class com.ganitsetu.app.game.ui.** {
    *** Companion;
}
-keepclasseswithmembers class com.ganitsetu.app.game.ui.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep enum com.ganitsetu.app.game.engine.AcademicTier { *; }
-keep enum com.ganitsetu.app.game.engine.GameMode { *; }
-keep enum com.ganitsetu.app.game.engine.Difficulty { *; }
-keep enum com.ganitsetu.app.game.engine.PowerUpType { *; }

# Keep GatiGanit Navigation routes & serialized enums
-keep,includedescriptorclasses class com.ganitsetu.app.game.car.navigation.**$$serializer { *; }
-keepclassmembers class com.ganitsetu.app.game.car.navigation.** {
    *** Companion;
}
-keepclasseswithmembers class com.ganitsetu.app.game.car.navigation.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep enum com.ganitsetu.app.game.car.engine.CarGameMode { *; }
-keep enum com.ganitsetu.app.game.car.engine.CarStyle { *; }
-keep enum com.ganitsetu.app.game.car.engine.CarGamePhase { *; }

# Keep Room Database, generated Impl, Entities & DAOs across migrations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
