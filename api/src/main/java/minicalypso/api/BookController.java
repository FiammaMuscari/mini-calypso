package minicalypso.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import minicalypso.api.Dtos.ActionResult;
import minicalypso.api.Dtos.AmendRequest;
import minicalypso.api.Dtos.BalanceView;
import minicalypso.api.Dtos.ConfigView;
import minicalypso.api.Dtos.EndOfDayResult;
import minicalypso.api.Dtos.EventView;
import minicalypso.api.Dtos.NewTradeRequest;
import minicalypso.api.Dtos.PositionView;
import minicalypso.api.Dtos.PostingView;
import minicalypso.api.Dtos.Reference;
import minicalypso.api.Dtos.Status;
import minicalypso.api.Dtos.TradeDetail;
import minicalypso.api.Dtos.TradeView;
import minicalypso.api.Dtos.TransferView;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** API REST del book. Toda la logica esta en el core y en las extensiones del banco. */
@RestController
@RequestMapping("/api")
@Validated
public class BookController {
    private final BookService book;

    public BookController(BookService book) {
        this.book = book;
    }

    @GetMapping("/status")
    public Status status() {
        return book.status();
    }

    @GetMapping("/reference")
    public Reference reference() {
        return book.reference();
    }

    @GetMapping("/config")
    public ConfigView config() {
        return book.config();
    }

    @GetMapping("/trades")
    public List<TradeView> trades() {
        return book.trades();
    }

    @GetMapping("/trades/{id}")
    public TradeDetail trade(@PathVariable @Min(1) long id) {
        return book.trade(id);
    }

    @PostMapping("/trades")
    public ActionResult enter(@Valid @RequestBody NewTradeRequest request) {
        return book.enter(request);
    }

    @PostMapping("/trades/{id}/actions/{action}")
    public ActionResult action(@PathVariable @Min(1) long id,
                               @PathVariable @Pattern(regexp = "VERIFY|CANCEL", message = "accion no permitida") String action) {
        return book.apply(id, action);
    }

    @PostMapping("/trades/{id}/amend")
    public ActionResult amend(@PathVariable @Min(1) long id, @Valid @RequestBody AmendRequest request) {
        return book.amend(id, request.quantity(), request.price());
    }

    @GetMapping("/transfers")
    public List<TransferView> transfers() {
        return book.transfers();
    }

    @GetMapping("/postings")
    public List<PostingView> postings() {
        return book.postings();
    }

    @GetMapping("/trial-balance")
    public List<BalanceView> trialBalance() {
        return book.trialBalance();
    }

    @GetMapping("/positions")
    public List<PositionView> positions() {
        return book.positions();
    }

    @GetMapping("/events")
    public List<EventView> events(@RequestParam(defaultValue = "100") @Min(1) @Max(200) int limit) {
        return book.events(limit);
    }

    @PostMapping("/end-of-day")
    public EndOfDayResult endOfDay() {
        return book.endOfDay();
    }

    @PostMapping("/demo/reset")
    public Status reset() {
        book.reset();
        return book.status();
    }
}
