package com.sasken.automation.jiraautomation.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.*;

@Service
public class JiraDeviceUpdateService {
	@Autowired
	private JiraService jiraService;

	public void updateGroupedDeviceIds(String coreId, String password, Map<String, List<String>> grouped,
			SseEmitter emitter) throws Exception {
		
		for(String dpm : grouped.keySet()) {

		    String devices =
		        String.join(",", grouped.get(dpm));

		    boolean done = false;
		    int retry = 0;

		    while(!done && retry < 5) {

		        try {

		            emitter.send("Processing " + dpm);

		            jiraService.updateDeviceOnly(
		                coreId,
		                password,
		                dpm,
		                devices
		            );

		            emitter.send(dpm + " updated ✅");

		            done = true;

		            // SUCCESS DELAY
		            Thread.sleep(2500);

		        }
		        catch(Exception e) {

		            if(e.getMessage().contains("429")) {

		                retry++;

		                emitter.send("⚠ Rate limit hit... retrying "
		                             + dpm + " (" + retry + ")");

		                // BACKOFF DELAY
		                Thread.sleep(5000);
		            }
		            else {

		                emitter.send("❌ Failed " + dpm);
		                done = true;
		            }
		        }
		    }
		}

	}
	public void updateDeviceAndSanity(
	        String coreId,
	        String password,
	        Map<String,List<String>> deviceMap,
	        Map<String,List<String>> sanityMap,
	        SseEmitter emitter) throws Exception
	{
	    for(String dpm : deviceMap.keySet()) {

	        String devices =
	            String.join(",", deviceMap.get(dpm));

	        String sanity =
	            String.join(",",
	                sanityMap.getOrDefault(dpm,
	                List.of("NA")));

	        boolean done = false;
	        int retry = 0;

	        while(!done && retry < 5) {

	            try {

	                emitter.send("Processing " + dpm);

	                jiraService.updateBoth(
	                    coreId,
	                    password,
	                    dpm,
	                    devices,
	                    sanity
	                );

	                emitter.send(dpm + " updated ✅");

	                done = true;
	                Thread.sleep(2500);

	            }
	            catch(Exception e) {

	                if(e.getMessage().contains("429")) {

	                    retry++;

	                    emitter.send("⚠ Rate limit retry "
	                                 + dpm + " ("+retry+")");

	                    Thread.sleep(5000);
	                }
	                else {

	                    emitter.send("❌ Failed " + dpm);
	                    done = true;
	                }
	            }
	        }
	    }
	}
}