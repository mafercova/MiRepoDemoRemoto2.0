import { useRef, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  Image,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { StatusBar } from 'expo-status-bar';
import * as ImagePicker from 'expo-image-picker';
import { WebView } from 'react-native-webview';
import { HTML_ANALIZADOR } from './detector';

const ANCHO_VISTA = 320;

export default function App() {
  const analizador = useRef(null);
  const [foto, setFoto] = useState(null);
  const [rostros, setRostros] = useState([]);
  const [cargando, setCargando] = useState(false);

  const enviarAlAnalizador = (resultado) => {
    if (resultado.canceled) {
      return;
    }
    const imagen = resultado.assets[0];
    setFoto(imagen);
    setRostros([]);
    setCargando(true);
    const origen = `data:image/jpeg;base64,${imagen.base64}`;
    analizador.current.injectJavaScript(`analizar(${JSON.stringify(origen)});true;`);
  };

  const recibirResultado = (evento) => {
    setCargando(false);
    if (evento.nativeEvent.data === 'error') {
      Alert.alert('Error', 'No se pudo leer la imagen.');
      return;
    }
    setRostros(JSON.parse(evento.nativeEvent.data));
  };

  const tomarFoto = async () => {
    const permiso = await ImagePicker.requestCameraPermissionsAsync();
    if (!permiso.granted) {
      Alert.alert('Permiso requerido', 'Activa el permiso de cámara para tomar fotos.');
      return;
    }
    enviarAlAnalizador(
      await ImagePicker.launchCameraAsync({ base64: true, quality: 0.5 })
    );
  };

  const elegirDeGaleria = async () => {
    enviarAlAnalizador(
      await ImagePicker.launchImageLibraryAsync({
        mediaTypes: ['images'],
        base64: true,
        quality: 0.5,
      })
    );
  };

  const alto = foto ? (foto.height * ANCHO_VISTA) / foto.width : 0;

  return (
    <ScrollView contentContainerStyle={estilos.contenedor}>
      <StatusBar style="dark" />
      <Text style={estilos.titulo}>Detector de rostros</Text>

      <View style={estilos.fila}>
        <Pressable style={estilos.boton} onPress={tomarFoto}>
          <Text style={estilos.textoBoton}>Tomar foto</Text>
        </Pressable>
        <Pressable style={estilos.boton} onPress={elegirDeGaleria}>
          <Text style={estilos.textoBoton}>Galería</Text>
        </Pressable>
      </View>

      {foto && (
        <View style={{ width: ANCHO_VISTA, height: alto }}>
          <Image source={{ uri: foto.uri }} style={{ width: ANCHO_VISTA, height: alto }} />
          {rostros.map((rostro, indice) => (
            <View
              key={indice}
              style={[
                estilos.marco,
                {
                  left: rostro.x * ANCHO_VISTA,
                  top: rostro.y * alto,
                  width: rostro.ancho * ANCHO_VISTA,
                  height: rostro.alto * alto,
                },
              ]}
            >
              <Text style={estilos.etiqueta}>{indice + 1}</Text>
            </View>
          ))}
        </View>
      )}

      {cargando && <ActivityIndicator size="large" style={estilos.espacio} />}

      {foto && !cargando && (
        <Text style={estilos.resumen}>
          {rostros.length === 0
            ? 'No se detectó ningún rostro'
            : `Rostros detectados: ${rostros.length}`}
        </Text>
      )}

      {rostros.map((rostro, indice) => (
        <View key={indice} style={estilos.tarjeta}>
          <Text style={estilos.tarjetaTitulo}>Rostro {indice + 1}</Text>
          <Text>Confianza: {Math.round(rostro.confianza * 100)}%</Text>
          <Text>Tamaño: {Math.round(rostro.ancho * 100)}% × {Math.round(rostro.alto * 100)}% de la imagen</Text>
        </View>
      ))}

      <View style={estilos.oculto}>
        <WebView
          ref={analizador}
          originWhitelist={['*']}
          source={{ html: HTML_ANALIZADOR }}
          onMessage={recibirResultado}
        />
      </View>
    </ScrollView>
  );
}

const estilos = StyleSheet.create({
  contenedor: {
    alignItems: 'center',
    paddingTop: 64,
    paddingBottom: 32,
    paddingHorizontal: 16,
    backgroundColor: '#f4f6fb',
  },
  titulo: { fontSize: 24, fontWeight: '700', marginBottom: 24 },
  fila: { flexDirection: 'row', gap: 12, marginBottom: 24 },
  boton: {
    backgroundColor: '#2f5bea',
    paddingVertical: 12,
    paddingHorizontal: 24,
    borderRadius: 8,
  },
  textoBoton: { color: '#fff', fontWeight: '600' },
  marco: { position: 'absolute', borderWidth: 2, borderColor: '#22c55e' },
  etiqueta: {
    backgroundColor: '#22c55e',
    color: '#fff',
    fontSize: 12,
    fontWeight: '700',
    alignSelf: 'flex-start',
    paddingHorizontal: 4,
  },
  espacio: { marginTop: 16 },
  resumen: { marginTop: 16, fontSize: 16, fontWeight: '600' },
  tarjeta: {
    width: ANCHO_VISTA,
    backgroundColor: '#fff',
    borderRadius: 8,
    padding: 12,
    marginTop: 12,
  },
  tarjetaTitulo: { fontWeight: '700', marginBottom: 4 },
  oculto: { width: 1, height: 1, opacity: 0 },
});
