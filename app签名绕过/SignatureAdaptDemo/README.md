# APK 签名绕过 Demo

用 A 签名安装，Hook 后返回 B。页面用 B 的 SHA-256 做一次本地校验，观察失败 → 通过 → 失败。

## 构建运行

需要 JDK 17、Python 3、SDK platform 35 和 build-tools。在本目录执行：

```powershell
python tools/build.py --sdk "<SDK目录>" --keystore "<签名文件.jks>" --password-file "<密码文件>" --alias "<别名>"
adb install -r artifacts/SignatureAdaptDemo.apk
adb shell am start -W -n com.example.signatureadaptdemo/.MainActivity
```

SDK 也可通过 `ANDROID_SDK_ROOT` 或 `ANDROID_HOME` 指定。密码文本文件放在仓库外。脚本离线调用 javac、D8、aapt、zipalign、apksigner，不依赖 Gradle。

A 来自指定 keystore。B 首次构建自动生成并保存在 `build/keys/`，APK 只打包其公开证书；清空 build 后会生成新的 B。

## 操作

1. 默认停用，查询返回 A，示例校验失败。
2. 点击“启用绕过”，查询返回 B，示例校验通过。
3. 点击“停用绕过”，恢复 A，示例校验失败。
4. 点击“运行一键自检”，检查三个阶段的六类查询，合计 18 项，结束后保持停用。

示例校验是将当前签名查询结果与 B 的指纹比较，不是系统安装验签。组合 flags 的旧签名保持 A，android 对照包的无效摘要查询保持 false。

导出自检报告：

```powershell
adb shell am start -W -n com.example.signatureadaptdemo/.MainActivity --es action test
adb pull /sdcard/Android/data/com.example.signatureadaptdemo/files/self-test.json self-test.json
```

## 代码入口

- `app/src/main/java/.../DemoApplication.java`：内存 DEX 加载。
- `app/src/main/java/.../MainActivity.java`：查询、示例校验与自检。
- `module/src/main/java/demo/payload/ModuleEntry.java`：四个 Hook。
- `module/src/main/java/top/canyie/pine/`：配套 Java 桥接。

[兼容性](../docs/compatibility.md) · [排错](../docs/troubleshooting.md) · [第三方来源](../THIRD_PARTY_NOTICES.md)
