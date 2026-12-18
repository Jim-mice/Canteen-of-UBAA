import config.CanteenConfiguration;
import order.DefaultOrderService;
import order.DefaultWorkloadCalculator;
import order.InMemoryOrderRepository;
import order.OrderRepository;
import order.OrderService;
import resource.DefaultResourceAllocator;
import resource.InMemoryResourceManager;
import resource.InMemoryWindowRepository;
import resource.ResourceAllocator;
import resource.ResourceManager;
import resource.WindowRepository;
import scheduling.DefaultSchedulerService;
import scheduling.FifoSchedulingStrategy;
import scheduling.SchedulerService;
import simulation.ManualSimulationClock;
import simulation.SimulationRunner;
import user.DefaultWindowAccessPolicy;
import user.GroupUser;
import user.InMemoryUserRepository;
import user.RegularUser;
import user.User;
import user.UserGroup;
import user.UserRepository;
import user.WindowAccessPolicy;

import java.time.Instant;
import java.util.Set;

/** Owns one fully wired in-memory system instance shared by CLI and Swing presentations. */
public final class CanteenRuntime {
    private final CanteenConfiguration configuration;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final WindowRepository windowRepository;
    private final ResourceManager resourceManager;
    private final ResourceAllocator resourceAllocator;
    private final WindowAccessPolicy windowAccessPolicy;
    private final ManualSimulationClock simulationClock;
    private final SimulationRunner simulationRunner;
    private final SchedulerService schedulerService;
    private final OrderService orderService;
    private final User regularUser;
    private final User hunanUser;

    private CanteenRuntime() {
        configuration = CanteenConfiguration.defaults();
        userRepository = new InMemoryUserRepository();
        orderRepository = new InMemoryOrderRepository();
        var windows = new InMemoryWindowRepository(configuration.windows());
        windowRepository = windows;
        resourceManager = new InMemoryResourceManager(windows);
        resourceAllocator = new DefaultResourceAllocator(resourceManager);
        windowAccessPolicy = new DefaultWindowAccessPolicy();
        var workloadCalculator = new DefaultWorkloadCalculator();
        simulationClock = new ManualSimulationClock(Instant.parse("2026-01-01T08:00:00Z"));
        simulationRunner = new SimulationRunner(simulationClock, orderRepository, workloadCalculator, resourceManager);
        schedulerService = new DefaultSchedulerService(new FifoSchedulingStrategy(), orderRepository,
                resourceAllocator, resourceManager, windowAccessPolicy, configuration.dishes(), simulationRunner::start);
        orderService = new DefaultOrderService(userRepository, orderRepository, windowAccessPolicy,
                schedulerService, simulationClock, configuration.dishes());
        regularUser = userRepository.save(new RegularUser("U-REG-1", "普通用户小明"));
        hunanUser = userRepository.save(new GroupUser("U-HUN-1", "湖南用户小湘", Set.of(UserGroup.HUNAN)));
    }

    /** Creates a clean system with default resources and two registered demonstration users. */
    public static CanteenRuntime createDefault() {
        return new CanteenRuntime();
    }

    public CanteenConfiguration configuration() { return configuration; }
    public UserRepository userRepository() { return userRepository; }
    public OrderRepository orderRepository() { return orderRepository; }
    public WindowRepository windowRepository() { return windowRepository; }
    public ResourceManager resourceManager() { return resourceManager; }
    public ResourceAllocator resourceAllocator() { return resourceAllocator; }
    public WindowAccessPolicy windowAccessPolicy() { return windowAccessPolicy; }
    public ManualSimulationClock simulationClock() { return simulationClock; }
    public SimulationRunner simulationRunner() { return simulationRunner; }
    public SchedulerService schedulerService() { return schedulerService; }
    public OrderService orderService() { return orderService; }
    public User regularUser() { return regularUser; }
    public User hunanUser() { return hunanUser; }
}
