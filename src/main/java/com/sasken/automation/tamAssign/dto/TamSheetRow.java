package com.sasken.automation.tamAssign.dto;

public class TamSheetRow {
	 private String issueKey;
	    private String tamCoreId;
	    private String preSoak;

	    public String getIssueKey() { return issueKey; }
	    public void setIssueKey(String issueKey) { this.issueKey = issueKey; }

	    public String getTamCoreId() { return tamCoreId; }
	    public void setTamCoreId(String tamCoreId) { this.tamCoreId = tamCoreId; }

	    public String getPreSoak() { return preSoak; }
	    public void setPreSoak(String preSoak) { this.preSoak = preSoak; }
}
