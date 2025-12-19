import java.util.*;

 class MediatorModulesDemo {

    static class Message {
        String type;
        String fromId;
        String payload;

        Message(String type, String fromId, String payload) {
            this.type = type;
            this.fromId = fromId;
            this.payload = payload;
        }

        @Override
        public String toString() {
            return "Message{type='" + type + "', from='" + fromId + "', payload='" + payload + "'}";
        }
    }

    interface Mediator {
        void register(Module module);
        void addRule(String messageType, String receiverModuleId);
        void send(Message message);
    }

    static class ModuleHub implements Mediator {
        private final Map<String, Module> modules = new HashMap<>();
        private final Map<String, List<String>> rules = new HashMap<>();

        @Override
        public void register(Module module) {
            modules.put(module.getId(), module);
        }

        @Override
        public void addRule(String messageType, String receiverModuleId) {
            rules.computeIfAbsent(messageType, k -> new ArrayList<>()).add(receiverModuleId);
        }

        @Override
        public void send(Message message) {
            List<String> receivers = rules.getOrDefault(message.type, Collections.emptyList());
            if (receivers.isEmpty()) {
                System.out.println("[HUB] No route for: " + message);
                return;
            }
            for (String rid : receivers) {
                Module target = modules.get(rid);
                if (target == null) {
                    System.out.println("[HUB] Receiver not found: " + rid);
                    continue;
                }
                if (!rid.equals(message.fromId)) {
                    target.onMessage(message);
                }
            }
        }
    }

    interface Module {
        String getId();
        void setMediator(Mediator mediator);
        void onMessage(Message message);
        default void emit(String type, String payload) {
            throw new UnsupportedOperationException("Mediator not set");
        }
    }

    static abstract class BaseModule implements Module {
        protected final String id;
        protected Mediator mediator;

        BaseModule(String id) { this.id = id; }

        @Override public String getId() { return id; }

        @Override public void setMediator(Mediator mediator) { this.mediator = mediator; }

        @Override
        public void emit(String type, String payload) {
            if (mediator == null) throw new RuntimeException("Mediator not set for module: " + id);
            mediator.send(new Message(type, id, payload));
        }
    }


    static class TemperatureSensor extends BaseModule {
        TemperatureSensor(String id) { super(id); }
        void measure(double temp) {
            if (temp > 28) emit("TEMP_HIGH", "temp=" + temp);
            else emit("TEMP_OK", "temp=" + temp);
        }
        @Override public void onMessage(Message message) {

        }
    }

    static class MotionSensor extends BaseModule {
        MotionSensor(String id) { super(id); }
        void detected() { emit("MOTION", "movement detected"); }
        @Override public void onMessage(Message message) { }
    }

    static class ControlPanelUI extends BaseModule {
        ControlPanelUI(String id) { super(id); }
        void userCommand(String cmd) { emit("UI_COMMAND", cmd); }
        @Override public void onMessage(Message message) {
            System.out.println("[UI] got -> " + message);
        }
    }

    static class AirConditionerActuator extends BaseModule {
        AirConditionerActuator(String id) { super(id); }
        @Override public void onMessage(Message message) {
            if ("TEMP_HIGH".equals(message.type)) {
                System.out.println("[AC] Cooling ON because " + message.payload);
            }
            if ("UI_COMMAND".equals(message.type) && message.payload.contains("AC_OFF")) {
                System.out.println("[AC] Cooling OFF by user");
            }
        }
    }

    static class LightActuator extends BaseModule {
        LightActuator(String id) { super(id); }
        @Override public void onMessage(Message message) {
            if ("MOTION".equals(message.type)) {
                System.out.println("[LIGHT] Turn ON (motion)");
            }
            if ("UI_COMMAND".equals(message.type) && message.payload.contains("LIGHT_OFF")) {
                System.out.println("[LIGHT] Turn OFF (user)");
            }
        }
    }

    static class DoorLockActuator extends BaseModule {
        DoorLockActuator(String id) { super(id); }
        @Override public void onMessage(Message message) {
            if ("UI_COMMAND".equals(message.type) && message.payload.contains("LOCK_DOOR")) {
                System.out.println("[DOOR] Locked by user");
            }
        }
    }

    static class AlarmModule extends BaseModule {
        AlarmModule(String id) { super(id); }
        @Override public void onMessage(Message message) {
            if ("MOTION".equals(message.type)) {
                System.out.println("[ALARM] ALERT! " + message.payload);
                emit("LOG", "Alarm triggered by motion");
            }
        }
    }

    static class LoggerModule extends BaseModule {
        LoggerModule(String id) { super(id); }
        @Override public void onMessage(Message message) {
            if ("LOG".equals(message.type) || "TEMP_HIGH".equals(message.type) || "MOTION".equals(message.type)) {
                System.out.println("[LOGGER] " + message);
            }
        }
    }

    static class NotificationModule extends BaseModule {
        NotificationModule(String id) { super(id); }
        @Override public void onMessage(Message message) {
            if ("TEMP_HIGH".equals(message.type)) {
                System.out.println("[NOTIFY] Push: High temperature! " + message.payload);
            }
            if ("MOTION".equals(message.type)) {
                System.out.println("[NOTIFY] Push: Motion detected!");
            }
        }
    }

    static class EnergyMonitorModule extends BaseModule {
        EnergyMonitorModule(String id) { super(id); }
        @Override public void onMessage(Message message) {
            if ("TEMP_HIGH".equals(message.type)) {
                emit("LOG", "EnergyMonitor: temp high -> possible AC usage");
            }
        }
    }

    public static void main(String[] args) {
        ModuleHub hub = new ModuleHub();

        TemperatureSensor temp = new TemperatureSensor("tempSensor");
        MotionSensor motion = new MotionSensor("motionSensor");
        ControlPanelUI ui = new ControlPanelUI("uiPanel");

        AirConditionerActuator ac = new AirConditionerActuator("ac");
        LightActuator light = new LightActuator("light");
        DoorLockActuator door = new DoorLockActuator("door");

        AlarmModule alarm = new AlarmModule("alarm");
        LoggerModule logger = new LoggerModule("logger");
        NotificationModule notify = new NotificationModule("notify");
        EnergyMonitorModule energy = new EnergyMonitorModule("energy");

        List<Module> all = Arrays.asList(temp, motion, ui, ac, light, door, alarm, logger, notify, energy);

        for (Module m : all) {
            m.setMediator(hub);
            hub.register(m);
        }

        hub.addRule("TEMP_HIGH", "ac");
        hub.addRule("TEMP_HIGH", "notify");
        hub.addRule("TEMP_HIGH", "logger");
        hub.addRule("TEMP_HIGH", "energy");

        hub.addRule("MOTION", "light");
        hub.addRule("MOTION", "alarm");
        hub.addRule("MOTION", "notify");
        hub.addRule("MOTION", "logger");

        hub.addRule("UI_COMMAND", "ac");
        hub.addRule("UI_COMMAND", "light");
        hub.addRule("UI_COMMAND", "door");
        hub.addRule("UI_COMMAND", "logger");
        hub.addRule("UI_COMMAND", "uiPanel");

        hub.addRule("LOG", "logger");

        System.out.println("=== Mediator demo start ===");
        temp.measure(30.5);
        motion.detected();
        ui.userCommand("LOCK_DOOR");
        ui.userCommand("LIGHT_OFF");
        ui.userCommand("AC_OFF");
        System.out.println("=== Mediator demo end ===");
    }
}
