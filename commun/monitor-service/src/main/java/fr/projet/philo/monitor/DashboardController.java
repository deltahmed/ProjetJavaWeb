package fr.projet.philo.monitor;

import fr.projet.philo.common.PhilosopherEvent;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    private static final int JOURNAL_SIZE = 40;
    private final EventStore store;

    public DashboardController(EventStore store) {
        this.store = store;
    }

    @GetMapping("/")
    public String dashboard(Model model) {
        List<PhilosopherEvent> history = store.history();
        List<PhilosopherEvent> last = history.subList(Math.max(0, history.size() - JOURNAL_SIZE), history.size());
        model.addAttribute("states", store.states().values());
        model.addAttribute("journal", last.reversed()); // plus récent en haut
        model.addAttribute("total", history.size());
        return "dashboard";
    }
}
