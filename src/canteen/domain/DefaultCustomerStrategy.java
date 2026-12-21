package canteen.domain;

import java.util.List;
import java.util.random.RandomGenerator;

/** Seeded demonstration stream: each automatic customer orders and visits a queue window. */
public final class DefaultCustomerStrategy implements CustomerStrategy {
    private static final String[][] TICKETS = {{"W5","beef-noodles"},{"W6","wonton"},{"W7","yellow-chicken"},{"W8","claypot"}};
    @Override public List<Arrival> arrivals(long fromSecond,long toSecond,RandomGenerator random) {
        if (fromSecond != toSecond || fromSecond == 0 || fromSecond % 60 != 0) return List.of();
        String[] choice=TICKETS[random.nextInt(TICKETS.length)];
        return List.of(new Arrival(fromSecond,"自动顾客-"+fromSecond,choice[0],choice[1],1,true,"W1","flatbread",1));
    }
}
