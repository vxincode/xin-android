# Retrofit、OkHttp、kotlinx.serialization 各自带有 consumer rules，这里只补充本项目需要的规则。

# Retrofit 解析接口方法时需要泛型签名与注解信息
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault
