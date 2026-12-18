package menu;

/** Illustrative serving times in seconds, including plating. */
public record LunchMenu(String name,int price,int seconds,int portions) {
    public static LunchMenu of(DishType type) {
        return switch (type) {
            case BEEF_NOODLES -> new LunchMenu("牛肉面",14,60,32);
            case WONTON -> new LunchMenu("馄饨",10,45,18);
            case YELLOW_BRAISED_CHICKEN -> new LunchMenu("黄焖鸡",16,20,5);
            case HUNAN_SPECIALTY -> new LunchMenu("湘味小炒",18,85,12);
        };
    }
}
