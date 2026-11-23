# 系统架构

项目不设置 Maven 标准源码根或额外架构层。`src/` 中的一级目录就是 Java 包，各实现类直接放在对应模块。

## 模块职责

- `user`：用户继承类型、用户组、用户 Repository 契约与窗口访问策略。
- `menu`：菜品类型和不可变菜品配置。
- `order`：订单及状态、资源需求、订单服务与 Repository 契约、工作量计算接口和拒绝异常。
- `resource`：窗口、厨师、资源分配结果、内存窗口 Repository、默认资源分配器和线程安全内存资源管理器。
- `scheduling`：调度服务契约、FIFO 策略和默认调度服务。
- `simulation`：仿真时钟契约、手动时钟和仿真运行器。
- `config`：默认菜单、窗口和厨师资源配置。
- `CanteenApplication.java`：默认包中的启动入口。

应用契约通过类型引用协作：订单模块使用用户、菜品与调度接口；调度模块使用订单和资源接口；资源分配器依赖订单与资源管理接口；配置模块装配用户组、菜品和窗口对象。B 的资源实现可独立用于资源分配测试。当前 CanteenApplication 仍使用演示资源管理器，正式 A、B、C 装配尚未完成。A 用户与订单实现留在独立分支，尚未合入本分支。

## 核心对象关系

```mermaid
classDiagram
  User <|-- RegularUser
  User <|-- GroupUser
  User *-- UserGroup : memberships
  Order *-- User : submitter
  Order *-- ResourceRequirement
  Order --> DishType
  DishDefinition --> DishType
  DishDefinition o-- UserGroup : optional permission
  Window *-- Chef
  Window --> DishType : serves
  ResourceAllocation o-- Window
  ResourceAllocation o-- Chef
  SchedulerService ..> SchedulingStrategy
  SchedulerService ..> ResourceAllocator
  DefaultResourceAllocator ..|> ResourceAllocator
  DefaultResourceAllocator ..> ResourceManager
  InMemoryResourceManager ..|> ResourceManager
  InMemoryResourceManager ..> InMemoryWindowRepository
  InMemoryWindowRepository ..|> WindowRepository
  OrderService ..> OrderRepository
  OrderService ..> SchedulerService
  WindowAccessPolicy ..> User
  WindowAccessPolicy ..> DishDefinition
  UserRepository ..> User
  OrderRepository ..> Order
  WindowRepository ..> Window
```

## 下单到完成的预期协作

```mermaid
sequenceDiagram
  actor User
  participant OS as OrderService
  participant OR as OrderRepository
  participant SS as SchedulerService
  participant ST as SchedulingStrategy
  participant AP as WindowAccessPolicy
  participant RA as ResourceAllocator
  participant RM as ResourceManager
  participant Runner as Simulation Runner (future)
  User->>OS: submit dish, amount, requirement
  OS->>OR: save order
  OS->>SS: enqueue order
  SS->>ST: order waiting orders
  SS->>AP: check dish access
  SS->>RA: try allocate
  RA->>RM: reserve chefs and windows
  alt resources are available
    RM-->>RA: allocation
    SS-->>OS: allocated order
    Runner->>RM: release original allocation token on completion
  else resources are busy
    RM-->>RA: empty allocation
    SS-->>OS: waiting order
  end
```

## 默认容量

`config.CanteenConfiguration.defaults()` 定义 8 个窗口和 45 名厨师：牛肉面 4 窗口按 3/3/2/2 分配；馄饨 2 窗口各 10 人；黄焖鸡 10 人；湘里湘外 5 人。湘里湘外要求 `user.UserGroup.HUNAN` 成员资格，其余菜品不要求专属用户组。

## 当前交付状态

- A：用户与订单实现位于 `feature/user-order`，尚未合入当前分支。
- B：资源管理、资源分配、窗口 Repository 和可校验自定义配置已接入当前分支。
- C：FIFO 调度与仿真执行器已存在；当前启动演示仍使用内嵌演示资源管理器。
- A、B、C 尚未完成正式集成。C 使用 B 资源管理器时，必须保存并释放 `tryAllocate` 返回的同一个 `ResourceAllocation` 对象。
