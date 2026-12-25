# سكانر فوتو — Scanner Photo

ماسح مستندات عربي بيحوّل الورق لـ PDF، ويعتمد على ML Kit Document Scanner من جوجل في التصوير وقص الحواف وتحسين الوضوح.

- Package: `com.ragab.scannerphoto`
- minSdk 24 · targetSdk 36
- بدون صلاحيات في المانيفست (الكاميرا ملك خدمات جوجل بلاي)
- كل المعالجة على الجهاز

## البناء
كل push على `main` بيبني APK للاختبار و AAB للنشر على Google Play من خلال GitHub Actions، والـ APK بيتنشر في Releases.
