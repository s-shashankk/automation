package com.sasken.automation.devicefetch.controller;
import com.sasken.automation.devicefetch.service.DeviceFetchService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/dpm")
@CrossOrigin
public class DeviceFetchController {
	 private final DeviceFetchService service;

	    public DeviceFetchController(DeviceFetchService service) {
	        this.service = service;
	    }

	    @PostMapping("/device-ids")
	    public Map<String, List<String>> fetchDeviceIds(
	            @RequestParam String workbookSheetUrl
	    ) {
	        return service.fetch(workbookSheetUrl);
	    }
}
