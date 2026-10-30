# =============================================================================
# 1. REGLAS ESPECÍFICAS PARA TU CÓDIGO (PROTECCIÓN CONTRA REFLECTION)
# =============================================================================

# Tu clase de datos debe conservar sus campos intactos para evitar que R8 
# optimice o elimine propiedades que Compose lee de forma asíncrona.
-keep class com.ivandev.compactpdf.MarcadorProcesado { *; }
-keep class com.ivandev.compactpdf.SearchResult { *; }

# =============================================================================
# 2. LIBRERÍA ANDROID-PDFVIEWER Y PDFIUMANDROID (CRÍTICO PARA TU PROYECTO)
# =============================================================================

# Tu código accede mediante Reflection a campos y métodos internos de PdfFile y PDFView.
# Esta regla evita que se renombren o eliminen esos miembros ocultos.
-keep class com.github.barteksc.pdfviewer.PdfFile {
    *** pdfiumCore;
    *** pdfDocument;
    *** mapRectToDevice(...);
}

-keep class com.github.barteksc.pdfviewer.PDFView {
    *** pdfFile;
}

# Tu clase PdfOutlineExtractor accede a los métodos JNI (nativos) ocultos de PdfiumCore
# y al puntero de memoria mNativeDocPtr dentro de PdfDocument.
-keep class com.shockwave.pdfium.PdfDocument {
    *** mNativeDocPtr;
}

-keep class com.shockwave.pdfium.PdfiumCore {
    *** nativeGetFirstChildBookmark(...);
    *** nativeGetSiblingBookmark(...);
    *** nativeGetBookmarkTitle(...);
    *** nativeGetBookmarkDestIndex(...);
}

# Mantener todas las firmas de métodos nativos (JNI) de la librería de PDFs
-keepclasseswithmembernames class com.shockwave.pdfium.PdfiumCore {
    native <methods>;
}

# =============================================================================
# 3. REGLAS PARA JETPACK COMPOSE Y VIEWMODEL
# =============================================================================

# Evita que se eliminen los ViewModels que inicializas dinámicamente por delegados
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}

# Conservar anotaciones vitales de Compose para el correcto funcionamiento en el Layout
-keepattributes *Annotation*,Signature,InnerClasses

# =============================================================================
# 4. OPTIMIZACIONES GENERALES DE RENDIMIENTO
# =============================================================================

# Permite una optimización más agresiva a nivel de bytecode a través de R8
-repackageclasses ''
-allowaccessmodification

# Elimina las llamadas de Log en la versión de producción para reducir peso y ganar velocidad
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
