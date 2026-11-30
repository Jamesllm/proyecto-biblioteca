package com.proyecto.biblioteca.config;

import com.proyecto.biblioteca.dto.DevolucionRequestDTO;
import com.proyecto.biblioteca.dto.PagoMultaRequestDTO;
import com.proyecto.biblioteca.models.*;
import com.proyecto.biblioteca.repositories.*;
import com.proyecto.biblioteca.services.MultaService;
import com.proyecto.biblioteca.services.PagoMultaService;
import com.proyecto.biblioteca.services.PrestamoService;
import com.proyecto.biblioteca.services.ReservaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Datos de demostración: completa cada tabla con más de 50 registros para presentar el sistema.
 * Se ejecuta después de DataInitializer y una sola vez (si ya existe el primer lector de demostración, no hace nada).
 * Los préstamos, devoluciones, multas, pagos y reservas pendientes se crean con los servicios,
 * así respetan las mismas reglas de negocio que la aplicación.
 * Se desactiva con la propiedad app.datos-demo.habilitado=false (variable de entorno DATOS_DEMO=false).
 */
@Component
@Order(2)
public class DatosDemo implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DatosDemo.class);

    /** Contraseña de todos los lectores de demostración. */
    public static final String CLAVE_LECTORES = "lector123";

    private record AutorDemo(String nombre, String nacionalidad) {}

    private record LibroDemo(String titulo, String autor, String categoria, String editorial, int anio, String sinopsis) {}

    private static final List<AutorDemo> AUTORES = List.of(
            new AutorDemo("Julio Ramón Ribeyro", "Peruana"),
            new AutorDemo("José María Arguedas", "Peruana"),
            new AutorDemo("César Vallejo", "Peruana"),
            new AutorDemo("Ciro Alegría", "Peruana"),
            new AutorDemo("Alfredo Bryce Echenique", "Peruana"),
            new AutorDemo("Ricardo Palma", "Peruana"),
            new AutorDemo("Abraham Valdelomar", "Peruana"),
            new AutorDemo("Clorinda Matto de Turner", "Peruana"),
            new AutorDemo("Jorge Basadre", "Peruana"),
            new AutorDemo("Pablo Neruda", "Chilena"),
            new AutorDemo("Gabriela Mistral", "Chilena"),
            new AutorDemo("Juan Rulfo", "Mexicana"),
            new AutorDemo("Octavio Paz", "Mexicana"),
            new AutorDemo("Carlos Fuentes", "Mexicana"),
            new AutorDemo("Laura Esquivel", "Mexicana"),
            new AutorDemo("Juan Carlos Onetti", "Uruguaya"),
            new AutorDemo("Mario Benedetti", "Uruguaya"),
            new AutorDemo("Eduardo Galeano", "Uruguaya"),
            new AutorDemo("Ernesto Sabato", "Argentina"),
            new AutorDemo("Adolfo Bioy Casares", "Argentina"),
            new AutorDemo("Alfonsina Storni", "Argentina"),
            new AutorDemo("Rómulo Gallegos", "Venezolana"),
            new AutorDemo("Alejo Carpentier", "Cubana"),
            new AutorDemo("José Martí", "Cubana"),
            new AutorDemo("Rubén Darío", "Nicaragüense"),
            new AutorDemo("Miguel Ángel Asturias", "Guatemalteca"),
            new AutorDemo("Augusto Roa Bastos", "Paraguaya"),
            new AutorDemo("Jorge Icaza", "Ecuatoriana"),
            new AutorDemo("Miguel de Cervantes", "Española"),
            new AutorDemo("Federico García Lorca", "Española"),
            new AutorDemo("Benito Pérez Galdós", "Española"),
            new AutorDemo("Carmen Laforet", "Española"),
            new AutorDemo("Miguel de Unamuno", "Española"),
            new AutorDemo("Camilo José Cela", "Española"),
            new AutorDemo("William Shakespeare", "Inglesa"),
            new AutorDemo("George Orwell", "Británica"),
            new AutorDemo("Jane Austen", "Británica"),
            new AutorDemo("Mary Shelley", "Británica"),
            new AutorDemo("Fiódor Dostoyevski", "Rusa"),
            new AutorDemo("León Tolstói", "Rusa"),
            new AutorDemo("Franz Kafka", "Checa"),
            new AutorDemo("Albert Camus", "Francesa"),
            new AutorDemo("Victor Hugo", "Francesa"),
            new AutorDemo("Antoine de Saint-Exupéry", "Francesa"),
            new AutorDemo("Ernest Hemingway", "Estadounidense"),
            new AutorDemo("Harper Lee", "Estadounidense"),
            new AutorDemo("Toni Morrison", "Estadounidense"),
            new AutorDemo("Dante Alighieri", "Italiana"),
            new AutorDemo("Umberto Eco", "Italiana"),
            new AutorDemo("Robert C. Martin", "Estadounidense"),
            new AutorDemo("Andrew S. Tanenbaum", "Estadounidense"),
            new AutorDemo("Thomas H. Cormen", "Estadounidense"),
            new AutorDemo("Yuval Noah Harari", "Israelí"),
            new AutorDemo("Stephen Hawking", "Británica"),
            new AutorDemo("Carl Sagan", "Estadounidense")
    );

    private static final List<String> CATEGORIAS = List.of(
            "Poesía", "Teatro", "Novela latinoamericana", "Novela peruana", "Literatura española",
            "Literatura clásica", "Literatura rusa", "Literatura francesa", "Literatura anglosajona",
            "Ciencia ficción", "Novela policial", "Literatura infantil y juvenil", "Crónica y tradición",
            "Historia del Perú", "Historia universal", "Filosofía", "Psicología", "Sociología", "Antropología",
            "Economía", "Derecho", "Ciencia política", "Educación", "Matemáticas", "Física", "Química",
            "Biología", "Astronomía", "Medicina", "Ingeniería de software", "Redes y comunicaciones",
            "Bases de datos", "Inteligencia artificial", "Algoritmos y estructuras de datos", "Arquitectura",
            "Arte y diseño", "Música", "Cine", "Fotografía", "Periodismo", "Lingüística", "Gastronomía",
            "Administración", "Contabilidad", "Marketing", "Ecología y medio ambiente", "Mitología",
            "Deportes", "Divulgación científica"
    );

    private static final List<String[]> EDITORIALES = List.of(
            new String[]{"Anagrama", "España"}, new String[]{"Tusquets Editores", "España"},
            new String[]{"Seix Barral", "España"}, new String[]{"Debolsillo", "España"},
            new String[]{"Cátedra", "España"}, new String[]{"Alianza Editorial", "España"},
            new String[]{"Editorial Gredos", "España"}, new String[]{"Salamandra", "España"},
            new String[]{"Lumen", "España"}, new String[]{"Ediciones Destino", "España"},
            new String[]{"Siruela", "España"}, new String[]{"Galaxia Gutenberg", "España"},
            new String[]{"Acantilado", "España"}, new String[]{"Paidós", "España"},
            new String[]{"Crítica", "España"}, new String[]{"Ariel", "España"},
            new String[]{"Debate", "España"}, new String[]{"Taurus", "España"},
            new String[]{"Reverté", "España"}, new String[]{"Marcombo", "España"},
            new String[]{"Anaya Multimedia", "España"}, new String[]{"Fondo de Cultura Económica", "México"},
            new String[]{"Ediciones Era", "México"}, new String[]{"Siglo XXI Editores", "México"},
            new String[]{"Editorial Porrúa", "México"}, new String[]{"Grijalbo", "México"},
            new String[]{"Pearson Educación", "México"}, new String[]{"McGraw-Hill Interamericana", "México"},
            new String[]{"Emecé Editores", "Argentina"}, new String[]{"Editorial Losada", "Argentina"},
            new String[]{"Eudeba", "Argentina"}, new String[]{"Adriana Hidalgo", "Argentina"},
            new String[]{"Biblioteca Ayacucho", "Venezuela"}, new String[]{"Monte Ávila Editores", "Venezuela"},
            new String[]{"Casa de las Américas", "Cuba"}, new String[]{"Editorial Universitaria", "Chile"},
            new String[]{"LOM Ediciones", "Chile"}, new String[]{"Editorial Norma", "Colombia"},
            new String[]{"Ediciones Peisa", "Perú"}, new String[]{"Fondo Editorial PUCP", "Perú"},
            new String[]{"Fondo Editorial UNMSM", "Perú"}, new String[]{"Instituto de Estudios Peruanos", "Perú"},
            new String[]{"Editorial Horizonte", "Perú"}, new String[]{"Estruendomudo", "Perú"},
            new String[]{"Mesa Redonda", "Perú"}, new String[]{"Gallimard", "Francia"},
            new String[]{"Oxford University Press", "Reino Unido"}, new String[]{"MIT Press", "Estados Unidos"}
    );

    private static final List<LibroDemo> LIBROS = List.of(
            new LibroDemo("Los gallinazos sin plumas", "Julio Ramón Ribeyro", "Cuento y Ensayo", "Ediciones Peisa", 1955, "Cuentos sobre la vida en los márgenes de la Lima de mediados del siglo XX."),
            new LibroDemo("Los ríos profundos", "José María Arguedas", "Novela peruana", "Editorial Horizonte", 1958, "Ernesto, un adolescente, vive el choque entre el mundo andino y el mundo criollo."),
            new LibroDemo("Los heraldos negros", "César Vallejo", "Poesía", "Mesa Redonda", 1918, "Primer poemario de Vallejo, marcado por el dolor y la pregunta por el destino."),
            new LibroDemo("El mundo es ancho y ajeno", "Ciro Alegría", "Novela peruana", "Ediciones Peisa", 1941, "La comunidad de Rumi defiende sus tierras frente al despojo de un hacendado."),
            new LibroDemo("Un mundo para Julius", "Alfredo Bryce Echenique", "Novela peruana", "Anagrama", 1970, "La infancia de un niño de la alta sociedad limeña y su mirada sobre la servidumbre."),
            new LibroDemo("Tradiciones peruanas", "Ricardo Palma", "Crónica y tradición", "Editorial Horizonte", 1872, "Relatos breves que mezclan historia, leyenda y humor sobre el Perú colonial y republicano."),
            new LibroDemo("El caballero Carmelo", "Abraham Valdelomar", "Cuento y Ensayo", "Mesa Redonda", 1918, "Cuento sobre un gallo de pelea y la infancia en Pisco."),
            new LibroDemo("Aves sin nido", "Clorinda Matto de Turner", "Novela peruana", "Fondo Editorial UNMSM", 1889, "Novela indigenista que denuncia los abusos contra las comunidades andinas."),
            new LibroDemo("Historia de la República del Perú", "Jorge Basadre", "Historia del Perú", "Fondo Editorial PUCP", 1939, "Estudio de la historia republicana del Perú desde la independencia."),
            new LibroDemo("Veinte poemas de amor y una canción desesperada", "Pablo Neruda", "Poesía", "Seix Barral", 1924, "Poemario sobre el amor, el deseo y la pérdida."),
            new LibroDemo("Cien sonetos de amor", "Pablo Neruda", "Poesía", "Seix Barral", 1959, "Sonetos dedicados a Matilde Urrutia."),
            new LibroDemo("Desolación", "Gabriela Mistral", "Poesía", "Editorial Universitaria", 1922, "Primer libro de poemas de la autora, Premio Nobel de Literatura 1945."),
            new LibroDemo("El llano en llamas", "Juan Rulfo", "Cuento y Ensayo", "Fondo de Cultura Económica", 1953, "Cuentos del campo mexicano tras la Revolución."),
            new LibroDemo("El laberinto de la soledad", "Octavio Paz", "Filosofía", "Fondo de Cultura Económica", 1950, "Ensayo sobre la identidad y la historia de México."),
            new LibroDemo("La muerte de Artemio Cruz", "Carlos Fuentes", "Novela latinoamericana", "Fondo de Cultura Económica", 1962, "Un hombre poderoso repasa su vida en su lecho de muerte."),
            new LibroDemo("Como agua para chocolate", "Laura Esquivel", "Realismo Mágico", "Grijalbo", 1989, "Historia de amor contada a través de recetas de cocina."),
            new LibroDemo("El astillero", "Juan Carlos Onetti", "Novela latinoamericana", "Debolsillo", 1961, "Larsen intenta rescatar un astillero en ruinas en Santa María."),
            new LibroDemo("La tregua", "Mario Benedetti", "Novela latinoamericana", "Editorial Losada", 1960, "Diario de un oficinista viudo que vuelve a enamorarse."),
            new LibroDemo("Las venas abiertas de América Latina", "Eduardo Galeano", "Historia universal", "Siglo XXI Editores", 1971, "Ensayo sobre la explotación económica de América Latina."),
            new LibroDemo("El túnel", "Ernesto Sabato", "Novela latinoamericana", "Seix Barral", 1948, "Un pintor confiesa el crimen de la mujer que obsesionaba."),
            new LibroDemo("La invención de Morel", "Adolfo Bioy Casares", "Ciencia ficción", "Emecé Editores", 1940, "Un fugitivo descubre en una isla una máquina que reproduce la realidad."),
            new LibroDemo("Ocre", "Alfonsina Storni", "Poesía", "Editorial Losada", 1925, "Poemario de madurez de la autora argentina."),
            new LibroDemo("Doña Bárbara", "Rómulo Gallegos", "Novela latinoamericana", "Biblioteca Ayacucho", 1929, "Civilización y barbarie en los llanos venezolanos."),
            new LibroDemo("El reino de este mundo", "Alejo Carpentier", "Realismo Mágico", "Seix Barral", 1949, "La revolución haitiana vista a través de lo real maravilloso."),
            new LibroDemo("Versos sencillos", "José Martí", "Poesía", "Casa de las Américas", 1891, "Poemas breves de tono íntimo y popular."),
            new LibroDemo("Azul", "Rubén Darío", "Poesía", "Cátedra", 1888, "Obra fundacional del modernismo hispanoamericano."),
            new LibroDemo("El señor presidente", "Miguel Ángel Asturias", "Novela latinoamericana", "Alianza Editorial", 1946, "Retrato de la vida bajo un dictador centroamericano."),
            new LibroDemo("Yo el supremo", "Augusto Roa Bastos", "Novela Histórica", "Siglo XXI Editores", 1974, "Novela sobre el dictador paraguayo José Gaspar Rodríguez de Francia."),
            new LibroDemo("Huasipungo", "Jorge Icaza", "Novela latinoamericana", "Editorial Losada", 1934, "Denuncia de la explotación indígena en la sierra ecuatoriana."),
            new LibroDemo("Don Quijote de la Mancha", "Miguel de Cervantes", "Literatura española", "Cátedra", 1605, "Las aventuras del hidalgo que quiso ser caballero andante."),
            new LibroDemo("Romancero gitano", "Federico García Lorca", "Poesía", "Cátedra", 1928, "Romances sobre el mundo gitano andaluz."),
            new LibroDemo("Fortunata y Jacinta", "Benito Pérez Galdós", "Literatura española", "Cátedra", 1887, "Dos mujeres unidas por el mismo hombre en el Madrid del siglo XIX."),
            new LibroDemo("Nada", "Carmen Laforet", "Literatura española", "Ediciones Destino", 1945, "Andrea llega a Barcelona tras la guerra civil a vivir con su familia."),
            new LibroDemo("Niebla", "Miguel de Unamuno", "Literatura española", "Cátedra", 1914, "Augusto Pérez descubre que es un personaje de ficción."),
            new LibroDemo("La familia de Pascual Duarte", "Camilo José Cela", "Literatura española", "Ediciones Destino", 1942, "Confesión de un campesino extremeño condenado a muerte."),
            new LibroDemo("Hamlet", "William Shakespeare", "Teatro", "Cátedra", 1603, "El príncipe de Dinamarca busca vengar la muerte de su padre."),
            new LibroDemo("1984", "George Orwell", "Ciencia ficción", "Debolsillo", 1949, "Winston Smith vive bajo la vigilancia del Gran Hermano."),
            new LibroDemo("Rebelión en la granja", "George Orwell", "Literatura anglosajona", "Debolsillo", 1945, "Fábula política sobre animales que toman el control de una granja."),
            new LibroDemo("Orgullo y prejuicio", "Jane Austen", "Literatura anglosajona", "Alianza Editorial", 1813, "Elizabeth Bennet y el señor Darcy superan sus prejuicios."),
            new LibroDemo("Frankenstein", "Mary Shelley", "Ciencia ficción", "Cátedra", 1818, "Un científico da vida a una criatura y no puede asumir las consecuencias."),
            new LibroDemo("Crimen y castigo", "Fiódor Dostoyevski", "Literatura rusa", "Alianza Editorial", 1866, "Raskólnikov comete un asesinato y enfrenta su culpa."),
            new LibroDemo("Ana Karénina", "León Tolstói", "Literatura rusa", "Alianza Editorial", 1877, "Una aristócrata rusa desafía las normas de su sociedad."),
            new LibroDemo("La metamorfosis", "Franz Kafka", "Literatura clásica", "Alianza Editorial", 1915, "Gregorio Samsa despierta convertido en un insecto."),
            new LibroDemo("El extranjero", "Albert Camus", "Literatura francesa", "Alianza Editorial", 1942, "Meursault narra con indiferencia los hechos que lo llevan a juicio."),
            new LibroDemo("Los miserables", "Victor Hugo", "Literatura francesa", "Alianza Editorial", 1862, "Jean Valjean busca redención en la Francia del siglo XIX."),
            new LibroDemo("El principito", "Antoine de Saint-Exupéry", "Literatura infantil y juvenil", "Salamandra", 1943, "Un piloto conoce en el desierto a un niño venido de otro planeta."),
            new LibroDemo("El viejo y el mar", "Ernest Hemingway", "Literatura anglosajona", "Debolsillo", 1952, "Santiago, un pescador anciano, lucha contra un gran pez."),
            new LibroDemo("Matar a un ruiseñor", "Harper Lee", "Literatura anglosajona", "Debolsillo", 1960, "Una niña observa el juicio a un hombre negro en Alabama."),
            new LibroDemo("Beloved", "Toni Morrison", "Literatura anglosajona", "Lumen", 1987, "Una mujer que escapó de la esclavitud es visitada por el pasado."),
            new LibroDemo("La divina comedia", "Dante Alighieri", "Literatura clásica", "Cátedra", 1321, "Viaje de Dante por el Infierno, el Purgatorio y el Paraíso."),
            new LibroDemo("El nombre de la rosa", "Umberto Eco", "Novela policial", "Lumen", 1980, "Un fraile investiga una serie de muertes en una abadía medieval."),
            new LibroDemo("Código limpio", "Robert C. Martin", "Ingeniería de software", "Anaya Multimedia", 2008, "Principios y prácticas para escribir código legible y mantenible."),
            new LibroDemo("Redes de computadoras", "Andrew S. Tanenbaum", "Redes y comunicaciones", "Pearson Educación", 1981, "Texto de referencia sobre protocolos y arquitectura de redes."),
            new LibroDemo("Introducción a los algoritmos", "Thomas H. Cormen", "Algoritmos y estructuras de datos", "MIT Press", 1990, "Diseño y análisis de algoritmos con estructuras de datos fundamentales."),
            new LibroDemo("Sapiens. De animales a dioses", "Yuval Noah Harari", "Historia universal", "Debate", 2011, "Breve historia de la humanidad desde la prehistoria."),
            new LibroDemo("Breve historia del tiempo", "Stephen Hawking", "Divulgación científica", "Crítica", 1988, "Del big bang a los agujeros negros, explicado para el público general."),
            new LibroDemo("Cosmos", "Carl Sagan", "Astronomía", "Planeta", 1980, "Recorrido por la evolución del universo y de la ciencia."),
            new LibroDemo("Conversación en La Catedral", "Mario Vargas Llosa", "Novela peruana", "Alfaguara", 1969, "Santiago Zavala se pregunta en qué momento se jodió el Perú."),
            new LibroDemo("La casa verde", "Mario Vargas Llosa", "Novela peruana", "Alfaguara", 1966, "Historias cruzadas entre Piura y la selva amazónica."),
            new LibroDemo("Crónica de una muerte anunciada", "Gabriel García Márquez", "Realismo Mágico", "Debolsillo", 1981, "Todo el pueblo sabía que iban a matar a Santiago Nasar."),
            new LibroDemo("El Aleph", "Jorge Luis Borges", "Cuento y Ensayo", "Debolsillo", 1949, "Cuentos sobre el infinito, los laberintos y la identidad."),
            new LibroDemo("Bestiario", "Julio Cortázar", "Cuento y Ensayo", "Alfaguara", 1951, "Primer libro de cuentos de Cortázar, donde lo fantástico irrumpe en lo cotidiano."),
            new LibroDemo("Eva Luna", "Isabel Allende", "Realismo Mágico", "Debolsillo", 1987, "Una narradora huérfana cuenta su vida y la de su país.")
    );

    private static final List<String> NOMBRES = List.of(
            "Andrea", "Bruno", "Camila", "Diego", "Elena", "Fernando", "Gabriela", "Hugo", "Isabel", "Jorge",
            "Karen", "Luis", "María", "Nicolás", "Olivia", "Pablo", "Rosa", "Sebastián", "Valeria", "Ximena"
    );
    private static final List<String> APELLIDOS = List.of(
            "Quispe", "Huamán", "Flores", "Sánchez", "Rojas", "Chávez", "Vásquez", "Torres", "Ramírez", "Castro",
            "Díaz", "Mendoza", "Salazar", "Paredes", "Gutiérrez", "Cruz", "Vargas", "Ríos", "Herrera", "Medina"
    );
    private static final List<String> CALLES = List.of(
            "Av. Balta", "Av. Bolognesi", "Calle San José", "Av. Grau", "Calle Elías Aguirre", "Av. Luis Gonzales"
    );
    private static final int TOTAL_LECTORES = 56;

    private final AutorRepository autorRepository;
    private final CategoriaRepository categoriaRepository;
    private final EditorialRepository editorialRepository;
    private final LibroRepository libroRepository;
    private final EjemplarRepository ejemplarRepository;
    private final UsuarioRepository usuarioRepository;
    private final ReservaRepository reservaRepository;
    private final PrestamoService prestamoService;
    private final MultaService multaService;
    private final PagoMultaService pagoMultaService;
    private final ReservaService reservaService;
    private final PasswordEncoder passwordEncoder;
    private final boolean habilitado;

    public DatosDemo(AutorRepository autorRepository, CategoriaRepository categoriaRepository,
                     EditorialRepository editorialRepository, LibroRepository libroRepository,
                     EjemplarRepository ejemplarRepository, UsuarioRepository usuarioRepository,
                     ReservaRepository reservaRepository, PrestamoService prestamoService,
                     MultaService multaService, PagoMultaService pagoMultaService,
                     ReservaService reservaService, PasswordEncoder passwordEncoder,
                     @Value("${app.datos-demo.habilitado:true}") boolean habilitado) {
        this.autorRepository = autorRepository;
        this.categoriaRepository = categoriaRepository;
        this.editorialRepository = editorialRepository;
        this.libroRepository = libroRepository;
        this.ejemplarRepository = ejemplarRepository;
        this.usuarioRepository = usuarioRepository;
        this.reservaRepository = reservaRepository;
        this.prestamoService = prestamoService;
        this.multaService = multaService;
        this.pagoMultaService = pagoMultaService;
        this.reservaService = reservaService;
        this.passwordEncoder = passwordEncoder;
        this.habilitado = habilitado;
    }

    @Override
    public void run(String... args) {
        if (!habilitado || usuarioRepository.findByEmail(emailLector(0)).isPresent()) {
            return;
        }
        log.info("Cargando datos de demostración...");
        cargarCatalogo();
        List<Ejemplar> ejemplares = cargarEjemplares();
        List<Usuario> lectores = cargarLectores();
        cargarCirculacion(lectores, ejemplares);
        cargarReservas(lectores);
        log.info("Datos de demostración cargados: {} libros, {} ejemplares, {} lectores nuevos.",
                LIBROS.size(), ejemplares.size(), lectores.size());
    }

    // ------------------------------------------------------------------ catálogo

    private void cargarCatalogo() {
        Set<String> autores = autorRepository.findAll().stream().map(Autor::getNombre).collect(Collectors.toSet());
        AUTORES.stream().filter(a -> !autores.contains(a.nombre()))
                .forEach(a -> autorRepository.save(new Autor(null, a.nombre(), a.nacionalidad(), null)));

        Set<String> categorias = categoriaRepository.findAll().stream().map(Categoria::getNombre).collect(Collectors.toSet());
        CATEGORIAS.stream().filter(c -> !categorias.contains(c))
                .forEach(c -> categoriaRepository.save(new Categoria(null, c, null)));

        Set<String> editoriales = editorialRepository.findAll().stream().map(Editorial::getNombre).collect(Collectors.toSet());
        EDITORIALES.stream().filter(e -> !editoriales.contains(e[0]))
                .forEach(e -> editorialRepository.save(new Editorial(null, e[0], e[1], null)));

        Map<String, Long> idAutor = porNombre(autorRepository.findAll(), Autor::getNombre, Autor::getId);
        Map<String, Long> idCategoria = porNombre(categoriaRepository.findAll(), Categoria::getNombre, Categoria::getId);
        Map<String, Long> idEditorial = porNombre(editorialRepository.findAll(), Editorial::getNombre, Editorial::getId);

        for (int i = 0; i < LIBROS.size(); i++) {
            LibroDemo l = LIBROS.get(i);
            String isbn = isbnDemo(i);
            Long autor = idAutor.get(l.autor());
            Long categoria = idCategoria.get(l.categoria());
            Long editorial = idEditorial.get(l.editorial());
            if (libroRepository.existsById(isbn) || autor == null || categoria == null || editorial == null) {
                continue;
            }
            libroRepository.save(new Libro(isbn, l.titulo(), l.sinopsis(), autor, categoria, editorial, l.anio()));
        }
    }

    private List<Ejemplar> cargarEjemplares() {
        String[] conservacion = {"EXCELENTE", "BUENO", "BUENO", "REGULAR"};
        List<Ejemplar> creados = new ArrayList<>();
        for (int i = 0; i < LIBROS.size(); i++) {
            String isbn = isbnDemo(i);
            if (!libroRepository.existsById(isbn) || !ejemplarRepository.findByIsbn(isbn).isEmpty()) {
                continue;
            }
            int copias = 1 + (i % 3);
            for (int c = 1; c <= copias; c++) {
                String ubicacion = "Estantería " + (char) ('D' + (i / 12)) + "-" + (1 + i % 6) + ", Nivel " + (1 + c % 4);
                creados.add(ejemplarRepository.save(
                        new Ejemplar(null, isbn, c, ubicacion, conservacion[(i + c) % 4], "DISPONIBLE")));
            }
        }
        return creados;
    }

    // ------------------------------------------------------------------ lectores

    private List<Usuario> cargarLectores() {
        String clave = passwordEncoder.encode(CLAVE_LECTORES);
        List<Usuario> lectores = new ArrayList<>();
        for (int i = 0; i < TOTAL_LECTORES; i++) {
            String nombre = NOMBRES.get(i % NOMBRES.size()) + " " + APELLIDOS.get((i * 7) % APELLIDOS.size())
                    + " " + APELLIDOS.get((i * 3 + 5) % APELLIDOS.size());
            String dni = String.valueOf(61000000 + i * 1031);
            if (usuarioRepository.findByDni(dni).isPresent() || usuarioRepository.findByEmail(emailLector(i)).isPresent()) {
                continue;
            }
            boolean docente = i % 4 == 3;
            String telefono = "+51 9" + String.format("%08d", 41000000 + i * 7919 % 9000000);
            String direccion = CALLES.get(i % CALLES.size()) + " " + (100 + i * 13) + ", Chiclayo";
            lectores.add(usuarioRepository.save(new Usuario(null, dni, nombre, emailLector(i), clave, telefono, direccion,
                    docente ? "DOCENTE" : "ESTUDIANTE", docente ? "ROLE_DOCENTE" : "ROLE_ESTUDIANTE", "ACTIVO")));
        }
        return lectores;
    }

    // ------------------------------------------------------------------ préstamos, devoluciones, multas y pagos

    private void cargarCirculacion(List<Usuario> lectores, List<Ejemplar> ejemplares) {
        if (lectores.isEmpty() || ejemplares.isEmpty()) {
            return;
        }
        LocalDateTime ahora = LocalDateTime.now();
        String[] metodos = {"EFECTIVO", "TARJETA", "TRANSFERENCIA", "YAPE_PLIN"};
        int cursorLector = 0;
        int cursorEjemplar = 0;
        int k = 0;

        // 52 devoluciones tardías con multa pagada, 40 a tiempo, 25 préstamos vigentes y 8 tardías sin pagar.
        List<String> plan = new ArrayList<>();
        plan.addAll(Collections.nCopies(52, "TARDE_PAGADA"));
        plan.addAll(Collections.nCopies(40, "A_TIEMPO"));
        plan.addAll(Collections.nCopies(25, "VIGENTE"));
        plan.addAll(Collections.nCopies(8, "TARDE_PENDIENTE"));

        for (String tipo : plan) {
            k++;
            Usuario lector = siguienteLectorActivo(lectores, cursorLector);
            Ejemplar ejemplar = lector == null ? null : siguienteEjemplarLibre(ejemplares, cursorEjemplar, lector.getId());
            if (lector == null || ejemplar == null) {
                continue;
            }
            cursorLector = lectores.indexOf(lector) + 1;
            cursorEjemplar = ejemplares.indexOf(ejemplar) + 1;

            LocalDateTime inicio = switch (tipo) {
                case "VIGENTE" -> ahora.minusDays(1 + (k % 24)).minusHours(k % 9);
                case "TARDE_PENDIENTE" -> ahora.minusDays(40 + k % 20);
                default -> ahora.minusDays(60 + (k * 5) % 240).minusHours(k % 11);
            };
            try {
                Prestamo prestamo = new Prestamo();
                prestamo.setIdEjemplar(ejemplar.getId());
                prestamo.setIdUsuario(lector.getId());
                prestamo.setFechaHoraPrestamo(inicio);
                prestamo = prestamoService.registrarPrestamo(prestamo);
                if ("VIGENTE".equals(tipo)) {
                    continue;
                }
                LocalDateTime devolucion = "A_TIEMPO".equals(tipo)
                        ? inicio.plusDays(4 + k % 10)
                        : inicio.plusDays(14 + 1 + k % 9).plusHours(k % 5);
                prestamoService.registrarDevolucion(prestamo.getId(),
                        new DevolucionRequestDTO(devolucion, k % 5 == 0 ? "EXCELENTE" : "BUENO", null, null));
                if ("TARDE_PAGADA".equals(tipo)) {
                    for (Multa multa : multaService.listarPorPrestamo(prestamo.getId())) {
                        pagoMultaService.procesarPago(multa.getId(),
                                new PagoMultaRequestDTO(multa.getMonto(), metodos[k % metodos.length], null));
                    }
                }
            } catch (RuntimeException e) {
                log.warn("Préstamo de demostración omitido: {}", e.getMessage());
            }
        }
    }

    /** Siguiente lector en estado ACTIVO a partir de la posición indicada (recorre la lista en círculo). */
    private Usuario siguienteLectorActivo(List<Usuario> lectores, int desde) {
        for (int i = 0; i < lectores.size(); i++) {
            Usuario candidato = lectores.get((desde + i) % lectores.size());
            Usuario actual = usuarioRepository.findById(candidato.getId()).orElse(null);
            if (actual != null && actual.isActivo()) {
                return actual;
            }
        }
        return null;
    }

    /** Siguiente ejemplar disponible de un libro que el lector no tenga ya prestado. */
    private Ejemplar siguienteEjemplarLibre(List<Ejemplar> ejemplares, int desde, Long idLector) {
        for (int i = 0; i < ejemplares.size(); i++) {
            Ejemplar candidato = ejemplares.get((desde + i) % ejemplares.size());
            Ejemplar actual = ejemplarRepository.findById(candidato.getId()).orElse(null);
            if (actual != null && actual.isDisponible()
                    && !prestamoService.tienePrestamoVigenteDelLibro(idLector, actual.getIsbn())) {
                return actual;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ reservas

    private void cargarReservas(List<Usuario> lectores) {
        if (lectores.isEmpty()) {
            return;
        }
        LocalDateTime ahora = LocalDateTime.now();
        String[] estadosPasados = {"ATENDIDA", "ATENDIDA", "CANCELADA", "EXPIRADA"};

        // 36 reservas ya cerradas (historial)
        for (int i = 0; i < 36; i++) {
            LocalDateTime fecha = ahora.minusDays(15 + i * 3L);
            reservaRepository.save(new Reserva(null, isbnDemo((i * 5) % LIBROS.size()),
                    lectores.get(i % lectores.size()).getId(), fecha, fecha.plusDays(3), estadosPasados[i % 4]));
        }

        // 20 reservas pendientes, creadas con el servicio para respetar las reglas de duplicados
        int creadas = 0;
        for (int i = 0; i < LIBROS.size() && creadas < 20; i++) {
            String isbn = isbnDemo((i * 5 + 3) % LIBROS.size());
            Usuario lector = lectores.get((i * 3) % lectores.size());
            try {
                reservaService.crearReserva(new Reserva(null, isbn, lector.getId(),
                        ahora.plusDays(1 + i % 10).withHour(10).withMinute(0).withSecond(0).withNano(0), null, null));
                creadas++;
            } catch (RuntimeException e) {
                log.debug("Reserva de demostración omitida: {}", e.getMessage());
            }
        }
    }

    // ------------------------------------------------------------------ utilidades

    private static String emailLector(int i) {
        String nombre = NOMBRES.get(i % NOMBRES.size()) + "." + APELLIDOS.get((i * 7) % APELLIDOS.size());
        String sinTildes = Normalizer.normalize(nombre, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.toLowerCase(Locale.ROOT) + (i + 1) + "@email.com";
    }

    /** ISBN-13 de demostración con dígito de control válido (prefijo 978-612, Perú). */
    private static String isbnDemo(int i) {
        String base = String.format("978612%06d", 460100 + i);
        int suma = 0;
        for (int d = 0; d < 12; d++) {
            suma += (base.charAt(d) - '0') * (d % 2 == 0 ? 1 : 3);
        }
        int control = (10 - suma % 10) % 10;
        return "978-612-" + base.substring(6) + "-" + control;
    }

    private static <T> Map<String, Long> porNombre(List<T> lista, Function<T, String> nombre, Function<T, Long> id) {
        return lista.stream().collect(Collectors.toMap(nombre, id, (a, b) -> a));
    }
}
