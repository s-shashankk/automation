package com.sasken.automation.tamAssign.controller;
import com.sasken.automation.tamAssign.service.TamAssignService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

@RestController
@RequestMapping("/tam")
public class TamAssignController {

    @Autowired
    private TamAssignService tamAssignService;

    @GetMapping(value="/assign", produces=MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter runTam(
            @RequestParam String workbookUrl,
            HttpSession session) {

        SseEmitter emitter = new SseEmitter(0L);

        SecurityContext context =
                SecurityContextHolder.getContext();

        new Thread(() -> {

            SecurityContextHolder.setContext(context);

            try {

                String coreId =
                        (String) session.getAttribute("coreId");

                String password =
                        (String) session.getAttribute("password");

                if(coreId == null || password == null) {
                    emitter.send("Jira Login Required!");
                    emitter.complete();
                    return;
                }

                tamAssignService.processTamAssign(
                        coreId,
                        password,
                        workbookUrl,
                        emitter
                );

                emitter.send("TAM Assign Done ✅");
                emitter.complete();

            } catch(Exception e) {

                try {
                    emitter.send("❌ " + e.getMessage());
                } catch(Exception ignored){}

                emitter.completeWithError(e);
            }

        }).start();

        return emitter;
    }
}
