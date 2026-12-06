# R8 rules for release. The app is hand-written Views with no reflection,
# serialization or network, so the default rules suffice. Keep stack traces
# readable in crash reports:
-keepattributes SourceFile,LineNumberTable
