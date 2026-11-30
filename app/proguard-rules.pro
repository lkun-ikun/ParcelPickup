# 保留系统组件（Manifest 里声明的类必须保留原名）
-keep class com.parcel.pickup.SmsReceiver { *; }
-keep class com.parcel.pickup.MainActivity { *; }
-keep class com.parcel.pickup.AddActivity { *; }

# 保留行号，方便崩溃时定位
-keepattributes SourceFile,LineNumberTable

# 把非组件类挪到默认包，增加反编译阅读成本
-repackageclasses ''
-allowaccessmodification
