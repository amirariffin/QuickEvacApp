package com.example.quickevac;

/** Records stored in Firebase Realtime Database. */
public class Models {
    public static class Area {
        public String id, name;
        public double lat, lng;
        public int capacity;
        public boolean open = true;
        public Area() {}
    }
    public static class Report {
        public String id, uid, type, description, photo, voice;
        public double lat, lng;
        public long time;
        public Report() {}
    }
    public static class Alert {
        public String id, title, message;
        public String level = "Info";
        public long time;
        public Alert() {}
    }
    public static class Checkin {
        public String uid, userName, areaId, areaName;
        public long time;
        public Checkin() {}
    }
    public static class Sos {
        public String uid, userName, phone;
        public double lat, lng;
        public long time;
        public Sos() {}
    }
}
