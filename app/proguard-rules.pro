# Sonara release-specific keep rules.
# Rhino's optional JavaBeans JSON introspection bridge references java.beans APIs
# that are not part of Android's runtime. They are not used by YouTube player
# signature deciphering. Suppress only these optional symbols; other missing-class checks remain active.
-dontwarn java.beans.BeanDescriptor
-dontwarn java.beans.BeanInfo
-dontwarn java.beans.IntrospectionException
-dontwarn java.beans.Introspector
-dontwarn java.beans.PropertyDescriptor
# AndroidX instrumentation is loaded in the target process and calls this Kotlin helper.
-keep class kotlin.LazyKt { *; }
