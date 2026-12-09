package ermiao.travelserver.controller;

import ermiao.travelserver.entity.ChatRequest;
import ermiao.travelserver.entity.Result;
import ermiao.travelserver.entity.TravelRecommend;
import ermiao.travelserver.entity.TravelRequest;
import ermiao.travelserver.service.TravelService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/travel")
public class TravelController {

    @Autowired
    private TravelService travelService;

    @PostMapping("/recommend")
    public Result<TravelRecommend> recommend(@Valid @RequestBody TravelRequest request) {
        TravelRecommend travelRecommend = travelService.recommend(request.getCity(), request.getDays(), request.getBudget());
        return Result.ok(travelRecommend);
    }

    @PostMapping(value = "/chat", produces = "text/event-stream")
    public SseEmitter chat(@Valid @RequestBody ChatRequest request) {
        return travelService.chat(request.getMessage());
    }
}
