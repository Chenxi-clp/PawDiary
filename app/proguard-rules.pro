# 数据库里按名字保存枚举（如 VACCINE、WALK），保留枚举名，防止混淆后老数据读不出来
-keepclassmembers enum com.pawdiary.app.data.** { *; }
