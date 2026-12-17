package dev.prism.player;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Russian -> English for the whole interface. The UI is built in code with
 * Russian literals, so English is applied to the view tree instead of editing
 * every call site; unknown strings simply stay Russian.
 */
final class Localizer {

    private static final Map<String, String> EXACT = new HashMap<>();
    private static final String[][] PAIRS = {
            {"Плеер", "Player"}, {"Телефон", "Library"}, {"Настройки", "Settings"},
            {"Темы", "Themes"}, {"Спектр", "Spectrum"}, {"Папки", "Folders"}, {"О приложении", "About"},
            {"Показывать приложение", "Show app"},
            {"Кнопки плеера-источника", "Source player buttons"},
            {"Авто-вход в PiP", "Auto-enter PiP"}, {"Скрывать управление", "Hide controls"},
            {"Выкл", "Off"}, {"Вкл", "On"},
            {"День/ночь", "Day/night"}, {"Система", "System"}, {"Тёмная", "Dark"}, {"Светлая", "Light"},
            {"Цветовая тема", "Color theme"}, {"Стандарт", "Standard"}, {"Радуга", "Rainbow"},
            {"Моно", "Mono"}, {"Неон", "Neon"}, {"Иридисцент", "Iridescent"},
            {"Распределение цвета", "Color distribution"}, {"По частоте", "By frequency"},
            {"Один цвет", "One color"}, {"По позиции", "By position"}, {"Инверсия", "Inverted"},
            {"Палитра", "Palette"}, {"Затемнение обложки", "Cover dimming"},
            {"Обложка на фоне", "Cover in the background"},
            {"Вид", "Style"}, {"Полосы", "Bars"}, {"Волна", "Wave"}, {"Лента", "Ribbon"},
            {"Точки", "Dots"}, {"Кольцо", "Ring"}, {"Площадь", "Area"}, {"Линии", "Lines"},
            {"Кольцо ×2", "Ring x2"}, {"Геометрия", "Geometry"}, {"Точки-волна", "Dot wave"},
            {"Орбита", "Orbit"}, {"Меридиан", "Meridian"}, {"Жидкость", "Liquid"},
            {"Halo: круг", "Halo: circle"}, {"Пики", "Peaks"}, {"Halo: цвет", "Halo: color"},
            {"Тема", "Theme"}, {"Дополнительный слой", "Extra layer"},
            {"Фон", "Behind"}, {"Перед", "In front"}, {"Внутри", "Inside"}, {"Снаружи", "Outside"},
            {"Прозрачность слоя", "Layer opacity"}, {"Яркость слоя", "Layer brightness"},
            {"Насыщенность слоя", "Layer saturation"}, {"Отражения", "Reflections"},
            {"Горизонт", "Horizontal"}, {"Вертикаль", "Vertical"}, {"Двойное", "Double"},
            {"Радиальное", "Radial"}, {"Тот же размер", "Same size"}, {"Внутрь", "Inward"},
            {"Наружу", "Outward"}, {"Плотность", "Density"}, {"Чувствительность", "Sensitivity"},
            {"Эквалайзер", "Equalizer"}, {"НЧ", "L"}, {"НСЧ", "LM"}, {"СЧ", "M"}, {"СВЧ", "HM"}, {"ВЧ", "H"},
            {"Кривая", "Curve"}, {"Симметрия", "Symmetry"}, {"Симметрия ↔", "Symmetry ↔"},
            {"Высокие в центре", "Highs in the center"}, {"Басы в центре", "Bass in the center"},
            {"Симметрия круга (справа/слева)", "Ring symmetry (left/right)"},
            {"Высокие сверху", "Highs on top"}, {"Басы сверху", "Bass on top"},
            {"Разделение вверх/вниз", "Up/down split"}, {"Центр", "Center"}, {"Низ", "Bottom"},
            {"Повтор по кругу", "Repeat around"}, {"Пресеты", "Presets"},
            {"Пресет 1", "Preset 1"}, {"Пресет 2", "Preset 2"}, {"Пресет 3", "Preset 3"}, {"Пресет 4", "Preset 4"},
            {"Тап - применить, долгое нажатие - сохранить текущий вид.", "Tap to apply, long press to save the current look."},
            {"Папки с музыкой", "Music folders"}, {"＋ Добавить папку", "＋ Add folder"},
            {"Пусто - показывать все папки. Тап по папке включает/выключает её.", "Empty - show all folders. Tap a folder to include or exclude it."},
            {"Все папки", "All folders"}, {"Источник звука", "Audio source"},
            {"Включить захват звука (для любого плеера)", "Enable audio capture (for any player)"},
            {"Захват звука: активен", "Audio capture: active"},
            {"Захват звука: выключен", "Audio capture: off"},
            {"Захват звука: нужно разрешение микрофона", "Audio capture: microphone permission needed"},
            {"Версия", "Version"}, {"Иконка приложения", "App icon"},
            {"Иконка на рабочем столе сменится через пару секунд.", "The home screen icon changes in a few seconds."},
            {"Доступ к уведомлениям: выдан", "Notification access: granted"},
            {"Доступ к уведомлениям: не выдан - нажми", "Notification access: not granted - tap"},
            {"Нет активного плеера", "No active player"},
            {"Включи музыку в любом приложении", "Play music in any app"},
            {"Нужен доступ к уведомлениям", "Notification access needed"},
            {"Нет доступа к музыке - нажми, чтобы разрешить", "No music access - tap to allow"},
            {"Музыки на телефоне не найдено", "No music found on the phone"},
            {"Добавить эту папку", "Add this folder"}, {"Отмена", "Cancel"},
            {"Нет доступа к музыке. Нажмите, чтобы разрешить.", "No music access. Tap to allow."},
            {"Нет доступа к микрофону: спектр не заработает. Нажмите, чтобы разрешить.", "No microphone access: the spectrum cannot work. Tap to allow."},
            {"Нет разрешения на уведомления. Нажмите, чтобы разрешить.", "No notification permission. Tap to allow."},
            {"Нет доступа к уведомлениям: Prism не видит другие плееры. Включите его в «Настройки → О приложении».", "No notification access: Prism cannot see other players. Enable it in Settings → About."},
            {"Впечатление...", "..."},
    };
    private static final Pattern TRACKS = Pattern.compile("^(\\d+) треков$");
    private static final Pattern VERSION = Pattern.compile("^Версия (.+)$");
    private static final Pattern PRESET = Pattern.compile("^Сохранён пресет (\\d+)$");

    static {
        for (String[] p : PAIRS) EXACT.put(p[0], p[1]);
    }

    static String t(String s) {
        if (s == null || s.isEmpty()) return s;
        String e = EXACT.get(s);
        if (e != null) return e;
        Matcher m = TRACKS.matcher(s);
        if (m.matches()) return m.group(1) + " tracks";
        m = VERSION.matcher(s);
        if (m.matches()) return "Version " + m.group(1);
        m = PRESET.matcher(s);
        if (m.matches()) return "Preset " + m.group(1) + " saved";
        return s;
    }

    /** Rewrites every TextView under v (cheap enough for a 500 ms tick). */
    static void apply(View v) {
        if (v instanceof TextView) {
            TextView tv = (TextView) v;
            CharSequence cur = tv.getText();
            String text = cur == null ? "" : cur.toString();
            String tr = t(text);
            if (!tr.equals(text)) tv.setText(tr);
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) apply(g.getChildAt(i));
        }
    }

    private Localizer() { }
}
