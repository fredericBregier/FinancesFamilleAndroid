-keep class com.fasterxml.jackson.databind.** { *; }
-keep interface com.fasterxml.jackson.databind.** { *; }
-keep class com.fasterxml.jackson.datatype.jsr310.** { *; }
-keepattributes *Annotation*,EnclosingMethod,InnerClasses,Signature

-keepclassmembers class * {
    @com.fasterxml.jackson.annotation.JsonCreator <init>(...);
    @com.fasterxml.jackson.annotation.JsonProperty *;
}

-keep class org.famille.finances.metier.dto.** {
    public <init>(...);
    public <fields>;
    public <methods>;
}

-dontwarn com.fasterxml.jackson.databind.**
