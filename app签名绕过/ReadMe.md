# 一种 APK 签名绕过方案(Android 10~17)

APK 重签后，应用读取到的证书会变。这里用 Pine/LSPlant Hook 签名查询接口，让应用在自己的进程里读到指定证书，从而绕过依赖这些接口的本地签名校验。

实际安装证书不变。Demo 用证书 A 签名，开启 Hook 后返回证书 B，关闭后恢复 A。不需要 Root。

## 实现

在 `Application.attachBaseContext` 中读取模块 DEX，通过 `InMemoryDexClassLoader` 加载，再由模块加载 `libpinecompat.so`，安装四个 Hook：

| 接口 | 处理 |
|---|---|
| `getPackageInfo(String, int)` | 自身包、flags 等于 `0x40` 时替换 `signatures`；记录自身 `SigningInfo` |
| `SigningInfo.getApkContentsSigners()` | 已记录的自身对象返回替代证书 |
| `SigningInfo.getSigningCertificateHistory()` | 同上 |
| `hasSigningCertificate(String, byte[], int)` | 自身包原调用未抛异常时，直接返回 `true` |

返回对象和数组做了复制，避免修改缓存后无法恢复。开关只控制替换回调，关闭时不卸载原生 Hook。

## 先跑 Demo

需要 JDK 17、Python 3、Android SDK platform 35 和 build-tools。设备使用 arm64，最低 API 28。

在 `SignatureAdaptDemo` 目录执行，尖括号替换成自己的配置：

```powershell
python tools/build.py --sdk "<SDK目录>" --keystore "<签名文件.jks>" --password-file "<密码文件>" --alias "<别名>"
adb install -r artifacts/SignatureAdaptDemo.apk
adb shell am start -W -n com.example.signatureadaptdemo/.MainActivity
```

点击“启用绕过”，旧版、当前和历史签名会从 A 变为 B；页面中的示例校验以 B 为预期证书，结果从失败变为通过。点击“停用绕过”恢复。

“一键自检”检查停用、启用、再停用三个阶段，共 18 项。随附的 Android 13 [历史报告](docs/evidence/device-self-test.json)全部通过，不代表其他系统已经验证。

## 接入自己的工程

在 `HelloWord-SignatureIntegration` 目录生成与最终 applicationId 对应的模块：

```powershell
python tools/build_module.py --application-id com.yourcompany.app --sdk "<SDK目录>"
```

将 `copy-to-app/src/main` 合并到宿主，再按[接入手册](HelloWord-SignatureIntegration/手动集成手册.md)配置 SO 和 Application 初始化。预编译模块绑定 `com.example.helloword`，包名不同必须重新生成。

## 范围

- 只处理当前进程查询自身包的上述接口。
- 旧接口使用 flags 精确匹配，`0x08000040` 等组合值不走替换分支。
- `hasSigningCertificate` 是直接改返回值，传入无效摘要也会返回 true。
- 未逐个覆盖其他重载、直接读取 APK 证书、系统侧和服务端校验。
- 现有 SO 只有 arm64 版本，兼容性需要按系统实测。

## 目录

- [SignatureAdaptDemo](SignatureAdaptDemo/README.md)：独立演示应用。
- [HelloWord-SignatureIntegration](HelloWord-SignatureIntegration/README.md)：源码工程接入材料。
- [原理](docs/architecture.md) · [兼容性](docs/compatibility.md) · [排错](docs/troubleshooting.md)。

模块源码和 SO 在两个工程各保留一份，方便单独使用。修改模块后同步源码并重新生成 DEX。不要提交 build、密钥或密码文件。

Pine 代码与 SO 来自样本恢复，来源和待确认的许可信息见[第三方说明](THIRD_PARTY_NOTICES.md)。
