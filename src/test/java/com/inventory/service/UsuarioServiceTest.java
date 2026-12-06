package com.inventory.service;

import com.inventory.model.User;
import com.inventory.model.Rol;
import com.inventory.model.Cliente;
import com.inventory.model.CategoryClient;
import com.inventory.model.DocumentoTipo;
import com.inventory.dto.UpdatePswUserDto;
import com.inventory.repository.CategoryClientRepository;
import com.inventory.repository.ClienteRepository;
import com.inventory.repository.DocumentoTipoRepository;
import com.inventory.repository.RolesRepository;
import com.inventory.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RolesRepository roleRepository;
    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private CategoryClientRepository categoryClientRepository;
    @Mock
    private DocumentoTipoRepository documentoTipoRepository;

    @InjectMocks
    private UsuarioService usuarioService;

    @Test
    void updatePasswordActualizaCuandoLaContrasenaActualCoincide() {
        User user = new User();
        user.setUsername("TECNICO");
        user.setPassword("encoded-old");

        when(userRepository.findByUsernameIgnoreCase("TECNICO")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Anterior123", "encoded-old")).thenReturn(true);
        when(passwordEncoder.encode("NuevaClave123")).thenReturn("encoded-new");

        Boolean updated = usuarioService.updatePassword("TECNICO", "Anterior123", "NuevaClave123");

        assertTrue(updated);
        assertEquals("encoded-new", user.getPassword());
        verify(userRepository).save(user);
    }

    @Test
    void updatePasswordFallaCuandoLaContrasenaActualNoCoincide() {
        User user = new User();
        user.setUsername("ADMIN");
        user.setPassword("encoded-old");

        when(userRepository.findByUsernameIgnoreCase("ADMIN")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Incorrecta123", "encoded-old")).thenReturn(false);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> usuarioService.updatePassword("ADMIN", "Incorrecta123", "NuevaClave123"));

        assertEquals("La contraseña actual no es correcta", exception.getMessage());
    }

    @Test
    void updatePasswordRechazaLaAusenciaDeLaContrasenaActual() {
        User user = new User();
        user.setUsername("ADMIN");
        user.setPassword("encoded-old");
        when(userRepository.findByUsernameIgnoreCase("ADMIN")).thenReturn(Optional.of(user));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> usuarioService.updatePassword("ADMIN", null, "NuevaClave123"));

        assertEquals("La contraseña actual es obligatoria", exception.getMessage());
        verify(passwordEncoder, never()).matches(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
        verify(userRepository, never()).save(user);
    }

    @Test
    void registerUserRechazaUnNombreDeUsuarioExistenteSinSobrescribirlo() {
        when(userRepository.existsById("ADMIN")).thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> usuarioService.registerUser(
                        new UpdatePswUserDto("ADMIN", "nueva-clave", new Rol("ADMIN"))));

        verify(userRepository, never()).save(org.mockito.ArgumentMatchers.any(User.class));
    }

    @Test
    void registerUserRechazaContrasenasMenoresDeOchoCaracteres() {
        when(userRepository.existsById("operador")).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
                () -> usuarioService.registerUser(
                        new UpdatePswUserDto("operador", "short", new Rol("TECNICO"))));

        verify(userRepository, never()).save(org.mockito.ArgumentMatchers.any(User.class));
    }

    @Test
    void registerClientAlwaysAssignsTheExistingClienteRoleAndCreatesItsClientProfile() {
        Rol clientRole = new Rol("CLIENTE");
        when(userRepository.findByUsername("buyer@example.test")).thenReturn(Optional.empty());
        when(clienteRepository.existsByNitAndTipoDocumentoId("123456", "CC")).thenReturn(false);
        when(roleRepository.findByName("CLIENTE")).thenReturn(clientRole);
        when(documentoTipoRepository.findById("CC"))
                .thenReturn(Optional.of(new DocumentoTipo("CC", "Cédula", true)));
        when(categoryClientRepository.findById("PART"))
                .thenReturn(Optional.of(new CategoryClient("PART", "Particular", true)));
        when(passwordEncoder.encode("secure-password")).thenReturn("encoded-password");

        User registered = usuarioService.registerClient(
                "buyer@example.test", "secure-password", "Ana", "Cliente",
                "3000000000", "123456", "CC", "Calle 1");

        assertEquals("CLIENTE", registered.getRole().getName());
        assertEquals("encoded-password", registered.getPassword());
        assertEquals("123456", registered.getCedula());
        verify(userRepository).save(registered);
        org.mockito.ArgumentCaptor<Cliente> clientCaptor =
                org.mockito.ArgumentCaptor.forClass(Cliente.class);
        verify(clienteRepository).save(clientCaptor.capture());
        assertEquals("buyer@example.test", clientCaptor.getValue().getEmail());
    }
}
