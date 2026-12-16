package com.pessoal.galeria_ney.infra.utils;

import com.pessoal.galeria_ney.domain.TipoObra;
import com.pessoal.galeria_ney.infra.exception.RegraDeNegocioException;

import java.net.URI;
import java.util.Set;
import java.util.regex.Pattern;

public class EmbedUrlResolver {

    private static final Set<String> HOSTS_YOUTUBE = Set.of("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be");
    private static final Set<String> HOSTS_SPOTIFY = Set.of("open.spotify.com", "spotify.com", "www.spotify.com");
    private static final Set<String> TIPOS_SPOTIFY = Set.of("track", "album", "playlist", "episode", "show", "artist");
    private static final Pattern ID_YOUTUBE = Pattern.compile("[A-Za-z0-9_-]+");
    private static final Pattern ID_SPOTIFY = Pattern.compile("[A-Za-z0-9]+");

    private EmbedUrlResolver() {
    }

    public static String getEmbedUrl(String url, TipoObra tipo) {
        // Imagem: a URL vem do storage e é validada no ObraService; aqui nunca pode derrubar uma listagem.
        if (tipo == TipoObra.IMAGEM) {
            return url;
        }

        if (url == null || url.isBlank()) {
            throw new RegraDeNegocioException("UrlMidia", "A URL não pode estar vazia.");
        }

        if (tipo == TipoObra.VIDEO_YOUTUBE) {
            return resolverYouTube(url.trim());
        } else if (tipo == TipoObra.AUDIO_SPOTIFY) {
            return resolverSpotify(url.trim());
        }

        return url;
    }

    /** Aceita apenas http(s) e devolve o URI, ou null se for inválido (ex.: javascript:, data:). */
    public static URI parseHttpUri(String url) {
        try {
            URI uri = new URI(url);
            String esquema = uri.getScheme();
            if (esquema == null || !(esquema.equalsIgnoreCase("https") || esquema.equalsIgnoreCase("http"))
                    || uri.getHost() == null || uri.getUserInfo() != null) {
                return null;
            }
            return uri;
        } catch (Exception e) {
            return null;
        }
    }

    private static String resolverYouTube(String url) {
        URI uri = parseHttpUri(url);
        if (uri != null && HOSTS_YOUTUBE.contains(uri.getHost().toLowerCase())) {
            String host = uri.getHost().toLowerCase();
            String path = uri.getPath() == null ? "" : uri.getPath();
            String videoId = null;

            if (host.equals("youtu.be")) {
                videoId = primeiroSegmento(path, "/");
            } else if (path.startsWith("/shorts/")) {
                videoId = primeiroSegmento(path, "/shorts/");
            } else if (path.startsWith("/embed/")) {
                videoId = primeiroSegmento(path, "/embed/");
            } else if (path.equals("/watch")) {
                videoId = parametro(uri.getRawQuery(), "v");
            }

            if (videoId != null && ID_YOUTUBE.matcher(videoId).matches()) {
                return "https://www.youtube.com/embed/" + videoId;
            }
        }

        throw new RegraDeNegocioException("UrlMidia", "URL do YouTube em formato inválido. Use links padrão, youtu.be ou shorts.");
    }

    private static String resolverSpotify(String url) {
        URI uri = parseHttpUri(url);
        if (uri != null && HOSTS_SPOTIFY.contains(uri.getHost().toLowerCase()) && uri.getPath() != null) {
            String[] partes = uri.getPath().split("/");
            if (partes.length >= 2) {
                String tipoMidia = partes[partes.length - 2];
                String id = partes[partes.length - 1];
                if (TIPOS_SPOTIFY.contains(tipoMidia) && ID_SPOTIFY.matcher(id).matches()) {
                    return "https://open.spotify.com/embed/" + tipoMidia + "/" + id + "?utm_source=generator";
                }
            }
        }

        throw new RegraDeNegocioException("UrlMidia", "URL do Spotify em formato inválido. Copie o link direto da música.");
    }

    private static String primeiroSegmento(String path, String prefixo) {
        String resto = path.substring(prefixo.length());
        int barra = resto.indexOf('/');
        return barra >= 0 ? resto.substring(0, barra) : resto;
    }

    private static String parametro(String queryBruta, String nome) {
        if (queryBruta == null) return null;
        for (String par : queryBruta.split("&")) {
            if (par.startsWith(nome + "=")) {
                return par.substring(nome.length() + 1);
            }
        }
        return null;
    }
}
