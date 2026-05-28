# Android 智能家居 App 技术文档

## 一、项目概述

本 App 直接连接 Home Assistant，不经过后端。实现设备发现、绑定、控制、米家集成等功能。

## 二、架构

```
┌─────────────────────────────────────────────────────────────┐
│                        UI Layer                              │
│  MainActivity / DeviceControlDialog / DiscoveredDeviceAdapter│
└─────────────────────────┬───────────────────────────────────┘
                          │
┌─────────────────────────▼───────────────────────────────────┐
│                    ViewModel Layer                            │
│  MainViewModel - 管理状态、分发命令                           │
└─────────────────────────┬───────────────────────────────────┘
                          │
┌─────────────────────────▼───────────────────────────────────┐
│                   Repository Layer                            │
│  SmartHomeRepository - 业务逻辑聚合                           │
│  ├── HADirectClient (WebSocket) - 设备注册表访问               │
│  ├── HADirectService (Retrofit REST) - 状态获取/服务调用       │
│  ├── ConfigStorage (SharedPreferences) - HA 配置持久化        │
│  └── BoundDeviceStorage (SharedPreferences) - 绑定设备持久化   │
└─────────────────────────────────────────────────────────────┘
                          │
┌─────────────────────────▼───────────────────────────────────┐
│                    Home Assistant                             │
│  REST API (状态/服务) + WebSocket (注册表)                    │
└─────────────────────────────────────────────────────────────┘
```

## 三、核心组件

### 1. HADirectClient (WebSocket)
负责 HA 注册表访问（需要 WebSocket）：

```java
// 获取设备注册表
wsCall("config/device_registry/list") → List<device>

// 获取实体注册表（含 device_id）
wsCall("config/entity_registry/list") → List<entity>

// 获取区域注册表
wsCall("config/area_registry/list") → List<area>
```

**注册表 API 必须用 WebSocket**，因为 HA REST API 不支持这些端点。

### 2. HADirectService (Retrofit REST)
负责状态获取和服务调用：

```java
// 获取所有实体状态
GET /api/states → List<State>

// 获取单个实体状态
GET /api/states/{entity_id}

// 调用服务
POST /api/services/{domain}/{service} → 控制设备
```

### 3. SmartHomeRepository
聚合所有数据操作：

```java
// 配置管理
saveConfig(HAConfig)      // 保存并配置客户端
getHAConfig()             // 获取配置
isConfigured()            // 是否已配置

// 设备发现
discoverDevices()         // 返回 DiscoveredDevice 列表（按 HA 设备分组）

// 设备绑定
bindDevice(BindRequest)   // 添加到本地存储
unbindDevice(id)          // 从本地存储移除
getDevices()               // 获取已绑定设备

// 设备控制
getDeviceState(entityId)   // 获取单个实体状态
controlDevice(entityId, request)  // 调用 HA 服务

// 米家集成
getXiaomiStatus()          // 检查米家是否配置
installXiaomi()             // 引导用户去 HA 网页端安装
startXiaomiConfigFlow()    // 启动配置流程
unbindXiaomi()             // 解除米家绑定
```

## 四、设备发现流程

```
┌──────────────────────────────────────────────────────────────┐
│  discoverDevices()                                            │
│  ─────────────────────────────────────────────────────────── │
│  1. WebSocket 获取 entity_registry                            │
│     → {entity_id, device_id, area_id}                        │
│                                                              │
│  2. WebSocket 获取 device_registry                            │
│     → {id, name, manufacturer, model}                       │
│                                                              │
│  3. REST 获取所有实体状态                                      │
│     → {entity_id, state, attributes}                         │
│                                                              │
│  4. WebSocket 获取 area_registry                              │
│     → {area_id, name}                                        │
│                                                              │
│  5. 按 device_id 分组                                         │
│     - 同一 device_id 的 entity 合并为一个 DiscoveredDevice    │
│     - 无 device_id 的 entity 作为独立设备                     │
│                                                              │
│  6. 构建 capabilities 列表                                    │
│     [{entity_id, domain, name}, ...]                         │
│                                                              │
│  7. 返回按 HA 设备分组的设备列表                               │
└──────────────────────────────────────────────────────────────┘
```

## 五、设备绑定流程

```
┌──────────────────────────────────────────────────────────────┐
│  bindDevice(device, name, room)                               │
│  ─────────────────────────────────────────────────────────── │
│  1. 创建 BoundDevice                                         │
│     - id: UUID.randomUUID()                                  │
│     - entity_id: capabilities[0].entity_id (primary)          │
│     - device_type: primary domain (climate/light/switch)     │
│     - ha_device_id: HA 设备注册表 ID                          │
│     - capabilities: 所有 entity 的能力列表                    │
│     - manufacturer/model/safety_level                        │
│                                                              │
│  2. 保存到 BoundDeviceStorage (SharedPreferences)            │
│     → JSON 格式持久化                                         │
└──────────────────────────────────────────────────────────────┘
```

**数据存储格式**：
```json
{
  "id": "uuid-xxx",
  "entity_id": "light.aupu_cn_xxx",
  "device_name": "浴霸",
  "device_type": "light",
  "room": "卫生间",
  "ha_device_id": "abc123",
  "capabilities": [
    {"entity_id": "light.xxx", "domain": "light", "name": "主灯"},
    {"entity_id": "climate.xxx", "domain": "climate", "name": "温控"},
    {"entity_id": "switch.xxx", "domain": "switch", "name": "夜灯"}
  ],
  "manufacturer": "奥普",
  "model": "Q360A3-Air"
}
```

## 六、设备控制流程（能力路由）

```
┌──────────────────────────────────────────────────────────────┐
│  控制决策流程                                                 │
│  ─────────────────────────────────────────────────────────── │
│  1. 用户点击按钮 (turn_on / set_preset_mode)                 │
│                                                              │
│  2. DeviceControlDialog.sendAction(action, params)           │
│     → 设置 domain = "light" 或 "climate"                     │
│                                                              │
│  3. MainViewModel.controlDevice(id, action)                   │
│     → 根据 action 类型选择 target domain                      │
│                                                              │
│     turn_on/turn_off     → 路由到 light entity                │
│     set_preset_mode      → 路由到 climate entity              │
│     set_temperature       → 路由到 climate entity             │
│                                                              │
│  4. 从 capabilities 找到对应 entity_id                        │
│     → findCapabilityEntity(device, domain)                   │
│                                                              │
│  5. SmartHomeRepository.controlDevice(entityId, request)     │
│     → POST /api/services/{domain}/{service}                  │
└──────────────────────────────────────────────────────────────┘
```

**路由规则**：
| Action | Target Domain | 原因 |
|--------|---------------|------|
| turn_on / turn_off | light | 主灯开关 |
| set_preset_mode | climate | 温控/模式控制 |
| set_temperature | climate | 温度调节 |

## 七、米家集成

```
┌──────────────────────────────────────────────────────────────┐
│  米家配置流程                                                 │
│  ─────────────────────────────────────────────────────────── │
│  1. 用户点击"配置米家"                                        │
│  2. 调用 startXiaomiConfigFlow()                              │
│     → POST /api/config/config_entries/flow                   │
│     → 获取 flow_id 和表单 schema                             │
│                                                              │
│  3. 显示表单让用户输入                                        │
│  4. 用户提交 → submitXiaomiConfigFlow(flow_id, data)         │
│     → POST /api/config/config_entries/flow/{flow_id}         │
│                                                              │
│  5. 轮询检查配置进度                                          │
│  6. 完成 → 刷新小米状态和设备列表                             │
└──────────────────────────────────────────────────────────────┘

┌──────────────────────────────────────────────────────────────┐
│  解绑米家                                                     │
│  ─────────────────────────────────────────────────────────── │
│  1. 获取配置条目 GET /api/config/config_entries/entry         │
│  2. 找到 domain="xiaomi_home" 的条目                         │
│  3. 删除每个条目 DELETE /api/config/config_entries/entry/{id}│
└──────────────────────────────────────────────────────────────┘
```

## 八、数据持久化

### ConfigStorage
保存 HA 连接配置：
```java
SharedPreferences: "smart_home_prefs"
├── ha_url: "http://homeassistant.local:8123"
├── ha_token: "long_lived_token"
└── home_name: "我的家"
```

### BoundDeviceStorage
保存已绑定设备：
```java
SharedPreferences: "smart_home_devices"
└── devices: "[{device1}, {device2}, ...]"  // JSON Array
```

## 九、启动恢复

```java
// AppComponent 构造时
public AppComponent(Context context) {
    this.configStorage = new ConfigStorage(context);
    this.deviceStorage = new BoundDeviceStorage(context);
    this.haClient = new HADirectClient();

    // 从存储恢复 HA 配置
    HAConfig savedConfig = configStorage.getConfig();
    if (savedConfig != null) {
        haClient.configure(savedConfig);
    }
}
```

## 十、关键文件

| 文件 | 职责 |
|------|------|
| `HADirectClient.java` | WebSocket 连接、注册表访问 |
| `HADirectService.java` | Retrofit REST API 定义 |
| `SmartHomeRepository.java` | 业务逻辑聚合 |
| `BoundDeviceStorage.java` | 设备本地存储 |
| `ConfigStorage.java` | HA 配置存储 |
| `MainViewModel.java` | 状态管理、命令分发 |
| `DeviceControlDialog.java` | 控制界面、能力路由 |
| `MainActivity.java` | 主界面 |

## 十一、API 调用示例

### 获取所有状态
```java
repository.getAllStates() → List<Map<String, Object>>
```

### 获取单个实体状态
```java
repository.getDeviceState("light.aupu_cn_xxx")
→ {entity_id, state: "on", attributes: {brightness: 255}}
```

### 控制设备
```java
// 开灯
ControlRequest("turn_on", null)
→ POST /api/services/light/turn_on {"entity_id": "light.xxx"}

// 调亮度
Map params = {brightness: 128}
ControlRequest("turn_on", params)
→ POST /api/services/light/turn_on {"entity_id": "light.xxx", "brightness": 128}

// 换气模式
Map params = {preset_mode: "换气"}
ControlRequest("set_preset_mode", params)
→ POST /api/services/climate/set_preset_mode {"entity_id": "climate.xxx", "preset_mode": "换气"}
```

## 十二、HA API Tester

HA API Tester 是一个调试工具，用于测试 Home Assistant 的 REST API 和 WebSocket API。

### 界面布局

```
┌─────────────────────────────────────────────────────────────┐
│ [←] HA API Tester                              [?]          │
├─────────────────────────────────────────────────────────────┤
│ ┌─ 连接状态 ───────────────────────────────────────────────┐│
│ │ ● 已连接  http://homeassistant.local:8123               ││
│ └──────────────────────────────────────────────────────────┘│
│ ┌─ 参考文档 ───────────────────────────────────────────────┐│
│ │ [HA能力发现.pdf]  [Android架构.pdf]                      ││
│ └──────────────────────────────────────────────────────────┘│
│ ┌─ 发送请求 ───────────────────────────────────────────────┐│
│ │ API: [下拉选择 /api/states                    ▼]        │
│ │      [自定义 endpoint 输入框]                             │
│ │ [GET▼] Body:                                             │
│ │ [JSON Body 输入框]                                        │
│ │                   [发送请求]                              │
│ └──────────────────────────────────────────────────────────┘│
│ ┌─ 快速操作 ───────────────────────────────────────────────┐│
│ │ [所有状态] [服务列表] [设备注册表] [实体注册表] [区域]   │
│ └──────────────────────────────────────────────────────────┘│
│ ┌─ 响应 ───────────────────────────────────────────────────┐│
│ │ 200  [复制]                                              │
│ │ ┌─────────────────────────────────────────────────────┐ ││
│ │ │ {                                              }      │ ││
│ │ │   "entity_id": "light.xxx",                        }  ││
│ │ │   "state": "on"                                    }  ││
│ │ └─────────────────────────────────────────────────────┘ ││
│ └──────────────────────────────────────────────────────────┘│
└─────────────────────────────────────────────────────────────┘
```

### 支持的 API

**REST API**：
| API | 说明 |
|-----|------|
| `GET /api/states` | 获取所有实体的当前状态 |
| `GET /api/states/{entity_id}` | 获取单个实体的状态 |
| `GET /api/services` | 获取所有可用的服务 |
| `GET /api/services/{domain}` | 获取特定 domain 的服务 |
| `GET /api/config/config_entries/entry` | 获取集成配置列表 |
| `POST /api/services/{domain}/{service}` | 调用服务（Body 需提供 entity_id） |

**WebSocket API**：
| API | 说明 |
|-----|------|
| `config/device_registry/list` | 设备注册表（按物理设备分组） |
| `config/entity_registry/list` | 实体注册表（含 entity_id → device_id 映射） |
| `config/area_registry/list` | 区域注册表 |
| `subscribe_events` | 订阅状态变化事件 |

### 核心功能

1. **自动填充**：选择 API 后，自定义 endpoint 自动填充为选中的 API
2. **方法切换**：点击 Method 按钮在 GET/POST/WS 之间切换
3. **快捷操作**：Chips 按钮一键调用常用 API
4. **PDF 参考**：可查看 HA 能力发现和 Android 架构文档
5. **复制响应**：一键复制返回的 JSON 数据

### WebSocket 认证流程

```
┌──────────────────────────────────────────────────────────────┐
│  WebSocket 连接流程                                           │
│  ─────────────────────────────────────────────────────────── │
│  1. 连接 ws://{host}/api/websocket                           │
│                                                              │
│  2. 收到 auth_required → 发送认证                            │
│     → {"type": "auth", "access_token": "xxx"}                │
│                                                              │
│  3. 收到 auth_ok → 发送实际请求                               │
│     → {"id": 1, "type": "config/device_registry/list"}       │
│                                                              │
│  4. 收到 result → 显示响应数据                                │
│     → {"id": 1, "type": "result", "success": true, ...}      │
└──────────────────────────────────────────────────────────────┘
```

### 关键文件

| 文件 | 职责 |
|------|------|
| `HAApiTesterActivity.java` | API 测试界面、OkHttp 客户端 |
| `activity_ha_api_tester.xml` | 布局文件（Cards、Chips、输入框） |
| `menu_api_tester.xml` | 工具栏菜单（帮助） |
| `file_paths.xml` | FileProvider 配置（PDF 分享） |