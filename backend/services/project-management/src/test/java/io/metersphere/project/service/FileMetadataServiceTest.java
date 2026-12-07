package io.metersphere.project.service;

import io.metersphere.project.domain.FileMetadata;
import io.metersphere.project.mapper.FileMetadataMapper;
import io.metersphere.sdk.exception.MSException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileMetadataServiceTest {

    @Mock
    private FileMetadataMapper fileMetadataMapper;
    @Mock
    private FileManagementService fileManagementService;
    @Spy
    @InjectMocks
    private FileMetadataService fileMetadataService;

    private FileMetadata fileMetadata;

    @BeforeEach
    void setUp() {
        fileMetadata = new FileMetadata();
        fileMetadata.setId("file-id");
        fileMetadata.setProjectId("owning-project");
        fileMetadata.setName("attachment");
        fileMetadata.setType("svg");
        when(fileMetadataMapper.selectByPrimaryKey("file-id")).thenReturn(fileMetadata);
    }

    @Test
    void rejectsDownloadAndPreviewFromAnotherProject() {
        assertEquals("file.not.exist", assertThrows(MSException.class,
                () -> fileMetadataService.downloadById("file-id", "other-project")).getMessage());
        assertEquals("file.not.exist", assertThrows(MSException.class,
                () -> fileMetadataService.downloadPreviewImgById("file-id", "other-project")).getMessage());
        verifyNoInteractions(fileManagementService);
    }

    @Test
    void returnsFileContentsForOwningProject() {
        byte[] contents = {1, 2, 3};
        doReturn(contents).when(fileMetadataService).getFileByte(fileMetadata);

        assertArrayEquals(contents, fileMetadataService.downloadById("file-id", "owning-project").getBody());
        assertArrayEquals(contents, fileMetadataService.downloadPreviewImgById("file-id", "owning-project").getBody());
    }
}
