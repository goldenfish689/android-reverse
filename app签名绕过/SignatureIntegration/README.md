# 源码工程接入

将 Demo 的签名绕过模块接入自己的 Android 工程。HelloWord 只是示例名称。

```powershell
python tools/build_module.py --application-id com.yourcompany.app --sdk "<SDK目录>"
```

然后把 `copy-to-app/src/main` 合并到宿主的 `app/src/main`，按[接入手册](手动集成手册.md)配置 SO 和初始化。

| 文件 | 用途 |
|---|---|
| `SignatureRuntime.java` | 模块加载与开关 |
| `SignatureChecks.java` | 查询与 18 项自检 |
| `SignatureTestActivity.java` | 可选测试页 |
| `assets/signature-module.dex` | 独立 Hook 模块 |
| `assets/demonstration-cert.der` | 替代证书 B |
| `jniLibs/arm64-v8a/libpinecompat.so` | 原生 Hook 库 |
| `module-src/` | 模块源码，不编进宿主 |
| `payload-info.json` | 包名和产物哈希 |

预编译 DEX 绑定 `com.example.helloword`，其他包名必须重新生成。默认关闭，进程之间独立，重启恢复关闭。

脚本只生成模块，不构建完整宿主 APK。宿主照常构建签名。
