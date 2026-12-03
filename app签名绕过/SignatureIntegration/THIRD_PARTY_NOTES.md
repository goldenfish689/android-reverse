# 复用来源与修改范围

来源是本工作区 r-PhonePe.apk 运行时导出的 DEX，以及同 APK 的 lib/arm64-v8a/libpinecompat.so。

复用了 Pine、PineHooker、PineNative、MethodHook 的反编译 Java 源码，以及未修改的 libpinecompat.so。
原生库 SHA-256：52419886c7aae069f1e3c188b650765778a68349172067f8e370731f9f5177f7。
它包含 Pine 兼容接口和 LSPlant 实现；本项目不声称这些第三方组件为原创，也未取得该二进制的完整上游构建工程或逐组件许可证清单。

为使提取代码独立编译，移除了原包的日志常量类依赖，将 java.vm.version 常量写回明文；将 Thread.onSpinWait 换为 Thread.yield；移除了在该方法内部已处理的多余 checked exception 声明。PineConfig 改为 Demo 本地配置，由动态模块内的类加载原生库。

ModuleEntry 和宿主 UI 是为本 Demo 编写的代码，复现原样本的四个 Hook 目标及签名返回值替换方式。
为使开关可逆，Demo 复制返回对象/数组，避免污染系统缓存；并额外追踪自身 SigningInfo 对象，防止改写其他包的 SigningInfo。

未复用原包的 Netvm 二进制、网络模块、短信模块、服务端配置、PhonePe 原证书和其他业务代码。
动态加载采用 Android InMemoryDexClassLoader，替代原包专有载荷容器。Demo APK 不声明网络、短信或存储权限。
