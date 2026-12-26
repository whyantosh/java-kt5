import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner input = new Scanner(System.in);
        System.out.println("Введите имя файла из папки data");
        String fileName = input.nextLine().trim();
        System.out.println("Введите полное имя класса");
        String className = input.nextLine().trim();

        try {
            Path file = Paths.get("data").resolve(fileName);
            if (!Paths.get("data").equals(file.getParent())) {
                System.out.println("Укажите только имя файла");
                return;
            }
            String text = Files.readString(file);
            ReflectionDeserializer reader = new ReflectionDeserializer();
            ReflectionSerializer writer = new ReflectionSerializer();
            Object object = reader.deserialize(text, className);

            System.out.println("Из файла");
            System.out.println(writer.serialize(object));
            if (object instanceof Meeting) {
                Meeting meeting = (Meeting) object;
                meeting.setTitle("Собрание группы");
                meeting.setUsersLimit(50);
            }

            String result = writer.serialize(object);
            Path output = file.resolveSibling("new_" + fileName);
            Files.writeString(output, result);
            System.out.println("Сохранено в " + output);
            System.out.println(result);
        } catch (IOException e) {
            System.out.println("Ошибка работы с файлом: " + e.getMessage());
        } catch (ReflectiveOperationException e) {
            System.out.println("Проверьте имя класса, конструктор и поля: " + e);
        } catch (IllegalArgumentException | java.time.DateTimeException e) {
            System.out.println("Ошибка в данных: " + e.getMessage());
        }
    }
}

class Meeting {
    private String title;
    private String description;
    private int usersLimit;
    private LocalDate startDate;
    private LocalTime startTimeFrom;
    private LocalTime startTimeTo;
    private LocalDateTime registrationAvailableUntil;

    public void setTitle(String title) {
        this.title = title;
    }

    public void setUsersLimit(int usersLimit) {
        this.usersLimit = usersLimit;
    }
}

class Formats {
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.uuuu");
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm:ss");
}

class ReflectionSerializer {
    public String serialize(Object object) throws IllegalAccessException {
        StringBuilder text = new StringBuilder();
        for (Field field : object.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            field.setAccessible(true);
            Object value = field.get(object);
            text.append("'").append(field.getName()).append("'='");
            text.append(format(value)).append("'\n");
        }
        return text.toString();
    }

    private String format(Object value) {
        if (value instanceof LocalDate) {
            return ((LocalDate) value).format(Formats.DATE);
        }
        if (value instanceof LocalTime) {
            return ((LocalTime) value).format(Formats.TIME);
        }
        if (value instanceof LocalDateTime) {
            return ((LocalDateTime) value).format(Formats.DATE_TIME);
        }
        return String.valueOf(value);
    }
}

class ReflectionDeserializer {
    public Object deserialize(String serializedData, String className)
            throws ReflectiveOperationException {
        Class<?> type = Class.forName(className);
        Object object = type.getDeclaredConstructor().newInstance();

        for (String line : serializedData.split("\\R")) {
            if (line.trim().isEmpty()) {
                continue;
            }
            int pos = line.indexOf("'='");
            if (pos < 2 || !line.startsWith("'") || !line.endsWith("'") || pos + 4 > line.length()) {
                throw new IllegalArgumentException(line);
            }
            String name = line.substring(1, pos);
            String value = line.substring(pos + 3, line.length() - 1);
            Field field = type.getDeclaredField(name);
            if (Modifier.isStatic(field.getModifiers())) {
                throw new IllegalArgumentException(name);
            }
            field.setAccessible(true);
            field.set(object, convert(value, field.getType()));
        }
        return object;
    }

    private Object convert(String value, Class<?> type) {
        if (type == String.class) {
            return value;
        }
        if (type == int.class || type == Integer.class) {
            return Integer.parseInt(value);
        }
        if (type == LocalDate.class) {
            return LocalDate.parse(value, Formats.DATE);
        }
        if (type == LocalTime.class) {
            return LocalTime.parse(value, Formats.TIME);
        }
        if (type == LocalDateTime.class) {
            return LocalDateTime.parse(value, Formats.DATE_TIME);
        }
        throw new IllegalArgumentException("Неизвестный тип " + type.getName());
    }
}
