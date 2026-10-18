package pl.edu.project.project.io;

import pl.edu.project.project.model.ImageModel;

import java.io.*;

public class PPMHandler {

    public static ImageModel loadPPM(File file) throws ImageLoadException {
        if (!file.exists()) {
            throw new ImageLoadException("Plik nie istnieje: " + file.getName());
        }
        if (!file.canRead()) {
            throw new ImageLoadException("Brak uprawnień do odczytu pliku: " + file.getName());
        }
        if (file.length() == 0) {
            throw new ImageLoadException("Plik jest pusty: " + file.getName());
        }

        try (BufferedInputStream bis = new BufferedInputStream(new FileInputStream(file))) {
            String magic = readToken(bis);

            if (magic == null) {
                throw new ImageLoadException("Nie udało się odczytać nagłówka pliku.");
            }

            if ("P3".equals(magic)) {
                return readP3Fast(bis);
            } else if ("P6".equals(magic)) {
                return readP6(bis);
            } else {
                throw new ImageLoadException(
                        "Nieobsługiwany format pliku.\n" +
                                "Oczekiwano P3 lub P6, otrzymano: \"" + magic + "\"\n\n" +
                                "Upewnij się, że plik jest w formacie PPM (P3 lub P6)."
                );
            }
        } catch (ImageLoadException e) {
            throw e; // przepuszczamy dalej
        } catch (NumberFormatException e) {
            throw new ImageLoadException(
                    "Uszkodzony nagłówek pliku PPM.\n" +
                            "Nie udało się odczytać szerokości, wysokości lub maxVal.", e
            );
        } catch (IOException e) {
            throw new ImageLoadException(
                    "Błąd odczytu pliku: " + e.getMessage(), e
            );
        }
    }

    // --- SZYBKA Implementacja P3 (ASCII) ---
    private static ImageModel readP3Fast(BufferedInputStream bis) throws IOException {
        // Wczytujemy CAŁY plik do tablicy bajtów dla maksymalnej wydajności.
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int bytesRead;
        while ((bytesRead = bis.read(buffer)) != -1) {
            baos.write(buffer, 0, bytesRead);
        }
        byte[] data = baos.toByteArray();

        int[] index = {0}; // Używamy tablicy, aby móc modyfikować indeks wewnątrz metody
        int length = data.length;

        int width = readIntFromBytes(data, index, length);
        int height = readIntFromBytes(data, index, length);
        int maxVal = readIntFromBytes(data, index, length);

        boolean is16Bit = maxVal > 255;
        if (is16Bit) {
            System.out.println("Wykryto 16-bitowy P3. Wartości zostaną przeskalowane do 8 bitów.");
        }

        ImageModel image = new ImageModel(width, height);
        int[] pixels = image.getPixels();
        int pixelIndex = 0;

        for (int i = 0; i < width * height; i++) {
            int r = readIntFromBytes(data, index, length);
            int g = readIntFromBytes(data, index, length);
            int b = readIntFromBytes(data, index, length);

            if (is16Bit) {
                r = (r * 255) / maxVal;
                g = (g * 255) / maxVal;
                b = (b * 255) / maxVal;
            }

            // Składamy ARGB bezpośrednio w tablicy
            pixels[pixelIndex++] = (255 << 24) | (r << 16) | (g << 8) | b;
        }

        return image;
    }

    // --- Metoda pomocnicza do szybkiego czytania liczb z byte[] ---
    private static int readIntFromBytes(byte[] data, int[] index, int length) throws IOException {
        int i = index[0];

        // 1. Pomijamy białe znaki i komentarze
        while (i < length) {
            char c = (char) (data[i] & 0xFF);
            if (c == '#') {
                while (i < length && data[i] != '\n' && data[i] != '\r') {
                    i++;
                }
            } else if (!Character.isWhitespace(c)) {
                break;
            }
            i++;
        }

        if (i >= length) {
            throw new IOException("Nieoczekiwany koniec pliku podczas czytania liczby.");
        }

        // 2. Czytamy cyfry
        int value = 0;
        while (i < length) {
            char c = (char) (data[i] & 0xFF);
            if (c >= '0' && c <= '9') {
                value = value * 10 + (c - '0');
                i++;
            } else {
                break;
            }
        }

        index[0] = i;
        return value;
    }

    // --- Implementacja P6 (Binary) ---
    private static ImageModel readP6(BufferedInputStream bis) throws IOException {
        int width = Integer.parseInt(readToken(bis));
        int height = Integer.parseInt(readToken(bis));
        int maxVal = Integer.parseInt(readToken(bis));

        if (maxVal > 255) {
            throw new IOException("Obsługiwane są tylko wartości maxVal <= 255 dla P6");
        }

        // KROK KRYTYCZNY: Zjadamy dokładnie jeden biały znak po maxVal
        bis.mark(1);
        int nextByte = bis.read();
        if (nextByte == -1) {
            throw new IOException("Nieoczekiwany koniec pliku po nagłówku.");
        }

        if (!Character.isWhitespace(nextByte)) {
            bis.reset();
        } else {
            // Sprawdzamy, czy nie ma drugiego białego znaku (np. \r\n w Windows)
            bis.mark(1);
            int anotherByte = bis.read();
            if (anotherByte == -1 || !Character.isWhitespace(anotherByte)) {
                bis.reset();
            }
        }

        ImageModel image = new ImageModel(width, height);
        byte[] rowBuffer = new byte[width * 3];
        int[] pixels = image.getPixels();
        int pixelIndex = 0;

        for (int y = 0; y < height; y++) {
            int bytesRead = bis.read(rowBuffer);
            if (bytesRead != rowBuffer.length) {
                throw new IOException("Nieoczekiwany koniec pliku podczas czytania wiersza " + y +
                        " (oczekiwano " + rowBuffer.length + " bajtów, przeczytano " + bytesRead + ")");
            }

            for (int x = 0; x < width; x++) {
                int r = rowBuffer[x * 3] & 0xFF;
                int g = rowBuffer[x * 3 + 1] & 0xFF;
                int b = rowBuffer[x * 3 + 2] & 0xFF;
                pixels[pixelIndex++] = (255 << 24) | (r << 16) | (g << 8) | b;
            }
        }

        return image;
    }

    // --- Metody pomocnicze ---

    // Czyta pojedynczy token (ciąg znaków) z pominięciem komentarzy i białych znaków.
    private static String readToken(BufferedInputStream bis) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;

        while ((c = bis.read()) != -1) {
            if (Character.isWhitespace(c)) continue;
            if (c == '#') {
                while ((c = bis.read()) != -1 && c != '\n' && c != '\r');
                continue;
            }
            break;
        }

        if (c == -1) return null;

        sb.append((char) c);
        while ((c = bis.read()) != -1) {
            if (Character.isWhitespace(c)) {
                break;
            }
            sb.append((char) c);
        }

        return sb.toString();
    }
}